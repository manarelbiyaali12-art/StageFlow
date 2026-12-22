package dev.stageflow.application;

import java.util.List;

import dev.stageflow.application.ApplicationDtos.*;
import dev.stageflow.interview.InterviewDtos.InterviewDto;
import dev.stageflow.interview.InterviewDtos.ScheduleRequest;
import dev.stageflow.interview.InterviewDtos.StudentResponse;
import dev.stageflow.interview.InterviewService;
import dev.stageflow.security.AuthUser;
import dev.stageflow.student.FileStorageService;
import dev.stageflow.student.StudentProfileController;
import dev.stageflow.shared.exception.NotFoundException;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Applications & interviews")
@RestController
@RequestMapping("/api/v1")
public class ApplicationController {

    private final StudentApplicationService studentApps;
    private final RecruiterApplicationService recruiterApps;
    private final InterviewService interviews;
    private final FileStorageService storage;

    public ApplicationController(StudentApplicationService studentApps, RecruiterApplicationService recruiterApps,
                                 InterviewService interviews, FileStorageService storage) {
        this.studentApps = studentApps;
        this.recruiterApps = recruiterApps;
        this.interviews = interviews;
        this.storage = storage;
    }

    // ------------------------------- student -------------------------------

    @PostMapping("/internships/{offerId}/applications")
    @ResponseStatus(HttpStatus.CREATED)
    public StudentApplicationDetail apply(@AuthenticationPrincipal AuthUser user, @PathVariable Long offerId,
                                          @Valid @RequestBody ApplyRequest req) {
        return studentApps.apply(user.id(), offerId, req);
    }

    @GetMapping("/me/applications")
    public List<StudentApplication> myApplications(@AuthenticationPrincipal AuthUser user) {
        return studentApps.list(user.id());
    }

    @GetMapping("/me/applications/{id}")
    public StudentApplicationDetail myApplication(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return studentApps.detail(user.id(), id);
    }

    @PostMapping("/me/applications/{id}/withdraw")
    public StudentApplicationDetail withdraw(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                             @Valid @RequestBody(required = false) WithdrawRequest req) {
        return studentApps.withdraw(user.id(), id, req == null ? null : req.reason());
    }

    @GetMapping("/me/applications/{id}/resume")
    public ResponseEntity<Resource> myApplicationResume(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return resume(studentApps.owned(user.id(), id));
    }

    @GetMapping("/me/interviews")
    public List<InterviewDto> myInterviews(@AuthenticationPrincipal AuthUser user) {
        return interviews.forStudent(user.id());
    }

    @PostMapping("/me/interviews/{id}/confirm")
    public InterviewDto confirm(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return interviews.confirm(user.id(), id);
    }

    @PostMapping("/me/interviews/{id}/reschedule-request")
    public InterviewDto reschedule(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @Valid @RequestBody StudentResponse req) {
        return interviews.requestReschedule(user.id(), id, req.message());
    }

    // ------------------------------ recruiter ------------------------------

    @GetMapping("/recruiter/offers/{offerId}/pipeline")
    public Pipeline pipeline(@AuthenticationPrincipal AuthUser user, @PathVariable Long offerId) {
        return recruiterApps.pipeline(user.id(), offerId);
    }

    @GetMapping("/recruiter/applications/{id}")
    public RecruiterApplicationDetail candidate(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return recruiterApps.detail(user.id(), id);
    }

    @PatchMapping("/recruiter/applications/{id}/status")
    public PipelineCard changeStatus(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                     @Valid @RequestBody StatusChangeRequest req) {
        return recruiterApps.changeStatus(user.id(), id, req.status(), req.note());
    }

    @PostMapping("/recruiter/applications/{id}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public NoteDto note(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @Valid @RequestBody NoteRequest req) {
        return recruiterApps.addNote(user.id(), id, req.body());
    }

    @GetMapping("/recruiter/applications/{id}/resume")
    public ResponseEntity<Resource> candidateResume(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return resume(recruiterApps.owned(user.id(), id));
    }

    @PostMapping("/recruiter/applications/{id}/interviews")
    @ResponseStatus(HttpStatus.CREATED)
    public InterviewDto schedule(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @Valid @RequestBody ScheduleRequest req) {
        return interviews.schedule(user.id(), id, req);
    }

    @GetMapping("/recruiter/interviews")
    public List<InterviewDto> companyInterviews(@AuthenticationPrincipal AuthUser user) {
        return interviews.forRecruiter(user.id());
    }

    @PutMapping("/recruiter/interviews/{id}")
    public InterviewDto updateInterview(@AuthenticationPrincipal AuthUser user, @PathVariable Long id, @Valid @RequestBody ScheduleRequest req) {
        return interviews.update(user.id(), id, req);
    }

    @PostMapping("/recruiter/interviews/{id}/cancel")
    public InterviewDto cancelInterview(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                        @Valid @RequestBody(required = false) StudentResponse req) {
        return interviews.cancel(user.id(), id, req == null ? null : req.message());
    }

    @PostMapping("/recruiter/interviews/{id}/complete")
    public InterviewDto completeInterview(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return interviews.complete(user.id(), id);
    }

    private ResponseEntity<Resource> resume(Application a) {
        if (a.getResumeStorageKey() == null) throw new NotFoundException("No resume was attached to this application.");
        return StudentProfileController.pdf(storage.load(a.getResumeStorageKey()), a.getResumeOriginalFilename());
    }
}
