package dev.stageflow.interview;

import java.time.Instant;

import jakarta.validation.constraints.*;

public final class InterviewDtos {

    private InterviewDtos() { }

    /** internalNotes is only filled for recruiters. */
    public record InterviewDto(Long id, Long applicationId, Long offerId, String offerTitle, String companyName,
                               String candidateName, Instant scheduledAt, int durationMinutes, InterviewMode mode,
                               String location, String meetingUrl, String instructions, InterviewStatus status,
                               String studentMessage, String internalNotes) {

        public static InterviewDto of(Interview i, boolean recruiterView) {
            var a = i.getApplication();
            return new InterviewDto(i.getId(), a.getId(), a.getOffer().getId(), a.getOffer().getTitle(),
                    a.getOffer().getCompany().getName(), recruiterView ? a.getStudent().getUser().getFullName() : null,
                    i.getScheduledAt(), i.getDurationMinutes(), i.getMode(), i.getLocation(), i.getMeetingUrl(),
                    i.getInstructions(), i.getStatus(), i.getStudentMessage(), recruiterView ? i.getInternalNotes() : null);
        }
    }

    public record ScheduleRequest(@NotNull @Future Instant scheduledAt,
                                  @Min(10) @Max(480) int durationMinutes,
                                  @NotNull InterviewMode mode,
                                  @Size(max = 255) String location,
                                  @Pattern(regexp = "^$|^https://.{3,490}$", message = "must be an https URL") String meetingUrl,
                                  @Size(max = 3000) String instructions,
                                  @Size(max = 3000) String internalNotes) { }

    public record StudentResponse(@Size(max = 500) String message) { }
}
