package dev.stageflow.application;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import dev.stageflow.interview.InterviewDtos.InterviewDto;
import dev.stageflow.internship.OfferDtos.CompanyRef;
import dev.stageflow.matching.MatchResult;
import dev.stageflow.student.StudentDtos.CandidateProfile;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ApplicationDtos {

    private ApplicationDtos() { }

    public record ApplyRequest(Long resumeId, @Size(max = 4000) String coverLetter) { }

    public record StatusChangeRequest(@NotNull ApplicationStatus status, @Size(max = 500) String note) { }

    public record WithdrawRequest(@Size(max = 500) String reason) { }

    public record NoteRequest(@NotNull @Size(min = 1, max = 3000) String body) { }

    public record HistoryEntry(Long id, ApplicationStatus from, ApplicationStatus to, String changedBy, String note, Instant at) {
        static HistoryEntry from(ApplicationStatusHistory h, boolean showNote) {
            return new HistoryEntry(h.getId(), h.getFromStatus(), h.getToStatus(),
                    h.getChangedBy() == null ? "StageFlow" : h.getChangedBy().getFullName(), showNote ? h.getNote() : null, h.getChangedAt());
        }
    }

    public record NoteDto(Long id, String author, String body, Instant createdAt) {
        static NoteDto from(ApplicationNote n) { return new NoteDto(n.getId(), n.getAuthor().getFullName(), n.getBody(), n.getCreatedAt()); }
    }

    /** Student "tracker" row. */
    public record StudentApplication(Long id, Long offerId, String offerTitle, CompanyRef company, String city,
                                     ApplicationStatus status, Integer matchScore, Instant submittedAt, Instant updatedAt,
                                     boolean withdrawable) { }

    public record StudentApplicationDetail(StudentApplication summary, String coverLetter, String resumeFilename,
                                           List<HistoryEntry> history, List<InterviewDto> interviews, Long conversationId) { }

    /** Kanban card on the recruiter pipeline. */
    public record PipelineCard(Long id, Long profileId, String candidateName, String headline, String university,
                               String studyLevel, Integer matchScore, ApplicationStatus status, Instant submittedAt,
                               Instant updatedAt, List<String> topSkills, Set<ApplicationStatus> allowedTargets) { }

    public record Pipeline(Long offerId, String offerTitle, List<PipelineCard> cards) { }

    public record RecruiterApplicationDetail(PipelineCard card, Long offerId, String offerTitle, CandidateProfile candidate,
                                             String coverLetter, String resumeFilename, MatchResult liveMatch,
                                             List<HistoryEntry> history, List<NoteDto> notes, List<InterviewDto> interviews,
                                             Long conversationId) { }
}
