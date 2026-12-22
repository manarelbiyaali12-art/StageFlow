package dev.stageflow.student;

import java.util.List;

import dev.stageflow.security.AuthUser;
import dev.stageflow.student.StudentDtos.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "Student profile")
@RestController
@RequestMapping("/api/v1/me")
public class StudentProfileController {

    private final StudentProfileService profiles;
    private final ResumeService resumes;
    private final FileStorageService storage;

    public StudentProfileController(StudentProfileService profiles, ResumeService resumes, FileStorageService storage) {
        this.profiles = profiles;
        this.resumes = resumes;
        this.storage = storage;
    }

    @GetMapping("/profile")
    public ProfileResponse profile(@AuthenticationPrincipal AuthUser user) {
        return profiles.get(user.id());
    }

    @PutMapping("/profile")
    public ProfileResponse update(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody ProfileUpdateRequest req) {
        return profiles.update(user.id(), req);
    }

    @PutMapping("/profile/skills")
    public ProfileResponse skills(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody SkillsUpdateRequest req) {
        return profiles.updateSkills(user.id(), req);
    }

    @GetMapping("/resumes")
    public List<ResumeDto> resumes(@AuthenticationPrincipal AuthUser user) {
        return resumes.list(user.id());
    }

    @PostMapping(value = "/resumes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ResumeDto upload(@AuthenticationPrincipal AuthUser user, @RequestParam("file") MultipartFile file,
                            @RequestParam(value = "label", required = false) String label) {
        return resumes.upload(user.id(), label, file);
    }

    @DeleteMapping("/resumes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        resumes.delete(user.id(), id);
    }

    @GetMapping("/resumes/{id}/file")
    public ResponseEntity<Resource> download(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        Resume r = resumes.owned(user.id(), id);
        return pdf(storage.load(r.getStorageKey()), r.getOriginalFilename());
    }

    /** Shared helper: PDFs are served as attachments with nosniff, never rendered from our origin. */
    public static ResponseEntity<Resource> pdf(Resource resource, String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(resource);
    }
}
