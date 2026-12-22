package dev.stageflow.auth;

import dev.stageflow.user.Role;
import jakarta.validation.constraints.*;

public final class AuthDtos {

    private AuthDtos() { }

    /** Public self-registration: only STUDENT or RECRUITER — ADMIN can never be self-assigned. */
    public enum AccountType { STUDENT, RECRUITER }

    public static final String PASSWORD_REGEX = "^(?=.*[A-Za-z])(?=.*\\d).+$";

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 190) String email,
            @NotBlank @Size(min = 10, max = 100, message = "must be at least 10 characters")
            @Pattern(regexp = PASSWORD_REGEX, message = "must contain letters and digits") String password,
            @NotBlank @Size(min = 2, max = 120) String fullName,
            @NotNull AccountType accountType,
            @Size(max = 120) String companyName,
            @Size(max = 100) String jobTitle,
            /** Optional: an invitation token makes the new recruiter join an existing company. */
            @Size(max = 100) String invitationToken) { }

    public record LoginRequest(@NotBlank @Email @Size(max = 190) String email, @NotBlank @Size(max = 100) String password, @Size(max = 6) String otp) { }

    public record EmailRequest(@NotBlank @Email @Size(max = 190) String email) { }

    public record TokenRequest(@NotBlank @Size(max = 100) String token) { }

    public record ResetPasswordRequest(
            @NotBlank @Size(max = 100) String token,
            @NotBlank @Size(min = 10, max = 100, message = "must be at least 10 characters")
            @Pattern(regexp = PASSWORD_REGEX, message = "must contain letters and digits") String newPassword) { }

    /** Change of password from an authenticated session (the current password is re-checked). */
    public record ChangePasswordRequest(
            @NotBlank @Size(max = 100) String currentPassword,
            @NotBlank @Size(min = 10, max = 100, message = "must be at least 10 characters")
            @Pattern(regexp = PASSWORD_REGEX, message = "must contain letters and digits") String newPassword) { }

    /** One active session as shown in account settings. Coarse device label only: no IP, no raw User-Agent. */
    public record SessionResponse(String id, String device, java.time.Instant createdAt, java.time.Instant lastActiveAt,
                                  boolean current) { }

    public record RegisterResponse(String email, boolean verificationRequired) { }

    /** Deliberately identical for existing and unknown e-mails (no account enumeration). */
    public record AcceptedResponse(String message) { }

    public record MeResponse(Long id, String email, String fullName, Role role, Long companyId, String companyName,
                             String companySlug, String companyRole, boolean onboardingComplete, boolean emailVerified) { }
}
