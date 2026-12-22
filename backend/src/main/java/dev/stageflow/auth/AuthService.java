package dev.stageflow.auth;

import dev.stageflow.security.TokenHashing;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import dev.stageflow.admin.AuditService;
import dev.stageflow.auth.AuthDtos.*;
import dev.stageflow.company.Company;
import dev.stageflow.company.CompanyMember;
import dev.stageflow.company.CompanyMemberRepository;
import dev.stageflow.company.CompanyRepository;
import dev.stageflow.company.InvitationService;
import dev.stageflow.mail.EmailCategory;
import dev.stageflow.mail.OutboxEmail;
import dev.stageflow.mail.EmailOutboxService;
import dev.stageflow.mail.EmailTemplates;
import dev.stageflow.security.JwtService;
import dev.stageflow.security.LoginAttemptService;
import dev.stageflow.security.SecurityProperties;
import dev.stageflow.shared.exception.ApiException;
import dev.stageflow.shared.exception.BadRequestException;
import dev.stageflow.shared.exception.ConflictException;
import dev.stageflow.shared.util.Slugs;
import dev.stageflow.student.StudentProfile;
import dev.stageflow.student.StudentProfileRepository;
import dev.stageflow.user.Role;
import dev.stageflow.user.User;
import dev.stageflow.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /**
     * Two tabs (or two parallel requests) refreshing with the same token a few ms apart is normal.
     * Within this window the "loser" only gets a fresh ACCESS token (same session): it receives NO new refresh token,
     * because the winner's response already sets the browser's single refresh cookie. A replayed stolen token therefore
     * yields at most one short-lived access token and no way to keep the session alive.
     * After the window, presenting a rotated token = replay => the whole session is revoked (ADR-029).
     */
    static final Duration ROTATION_GRACE = Duration.ofSeconds(5);

    /**
     * Result of a successful authentication. {@code refreshToken} is null only for the loser of a benign
     * concurrent refresh: the cookie written by the winner must then stay untouched.
     */
    public record Tokens(String accessToken, String refreshToken, User user) { }

    public static class UnauthorizedException extends ApiException {
        public UnauthorizedException(String code, String message) { super(HttpStatus.UNAUTHORIZED, code, message); }
    }

    private static final String GENERIC_ACCEPTED = "If an account exists for this address, an e-mail is on its way.";

    private final UserRepository users;
    private final StudentProfileRepository profiles;
    private final CompanyRepository companies;
    private final CompanyMemberRepository members;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final SecurityProperties props;
    private final LoginAttemptService loginAttempts;
    private final AuditService audit;
    private final UserTokenService userTokens;
    private final EmailOutboxService outbox;
    private final EmailTemplates templates;
    private final InvitationService invitations;
    private final SessionService sessions;
    private final Clock clock;
    private final dev.stageflow.security.MfaPolicy mfa;

    public AuthService(UserRepository users, StudentProfileRepository profiles, CompanyRepository companies,
                       CompanyMemberRepository members, RefreshTokenRepository refreshTokens, PasswordEncoder passwordEncoder,
                       JwtService jwtService, SecurityProperties props, LoginAttemptService loginAttempts, AuditService audit,
                       UserTokenService userTokens, EmailOutboxService outbox, EmailTemplates templates,
                       InvitationService invitations, SessionService sessions, Clock clock, dev.stageflow.security.MfaPolicy mfa) {
        this.users = users;
        this.profiles = profiles;
        this.companies = companies;
        this.members = members;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.props = props;
        this.loginAttempts = loginAttempts;
        this.audit = audit;
        this.userTokens = userTokens;
        this.outbox = outbox;
        this.templates = templates;
        this.invitations = invitations;
        this.sessions = sessions;
        this.clock = clock;
        this.mfa = mfa;
    }

    // ------------------------------------------------------------------ registration & verification

    /**
     * Creates an UNVERIFIED account and queues the verification e-mail (same transaction).
     * No session is opened until the address is confirmed.
     */
    @Transactional
    public RegisterResponse register(RegisterRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("email-taken", "An account already exists for this email.");
        }
        Role role = req.accountType() == AccountType.RECRUITER ? Role.RECRUITER : Role.STUDENT;
        User user = users.save(new User(email, passwordEncoder.encode(req.password()), req.fullName().trim(), role));

        if (role == Role.STUDENT) {
            profiles.save(new StudentProfile(user));
        } else if (req.invitationToken() != null && !req.invitationToken().isBlank()) {
            // Joining an existing company through an invitation: the invitation e-mail proves the address.
            invitations.acceptForNewUser(req.invitationToken(), user);
            user.markEmailVerified();
        } else {
            if (req.companyName() == null || req.companyName().isBlank()) {
                throw new BadRequestException("company-required", "Company name is required for recruiter accounts.");
            }
            Company company = companies.save(new Company(req.companyName().trim(), uniqueSlug(req.companyName())));
            members.save(new CompanyMember(company, user, CompanyMember.MemberRole.OWNER, req.jobTitle()));
        }
        audit.log(user.getId(), "USER_REGISTERED", "USER", user.getId(), role.name());
        if (!user.isEmailVerified()) {
            userTokens.issue(user, TokenPurpose.EMAIL_VERIFICATION).ifPresent(raw ->
                    outbox.enqueue(user, EmailCategory.ACCOUNT, templates.verifyEmail(user.getFullName(), raw), OutboxEmail.verificationKey(user.getRole())));
        }
        return new RegisterResponse(email, !user.isEmailVerified());
    }

    /** Confirms the address and opens a session (the link proves possession of the mailbox). */
    @Transactional(noRollbackFor = MfaLoginRequired.class)
    public Tokens verifyEmail(String rawToken, String userAgent) {
        User user = userTokens.consume(rawToken, TokenPurpose.EMAIL_VERIFICATION);
        user.markEmailVerified();
        audit.log(user.getId(), "EMAIL_VERIFIED", "USER", user.getId(), null);
        if (!user.isActive()) throw suspended();
        if (mfa.required(user)) throw new MfaLoginRequired();
        return issueTokens(user, sessions.open(user.getId(), userAgent));
    }

    @Transactional
    public AcceptedResponse resendVerification(String rawEmail) {
        users.findByEmailIgnoreCase(normalize(rawEmail)).filter(u -> !u.isEmailVerified() && u.isActive())
                .ifPresent(u -> userTokens.issue(u, TokenPurpose.EMAIL_VERIFICATION).ifPresent(raw ->
                        outbox.enqueue(u, EmailCategory.ACCOUNT, templates.verifyEmail(u.getFullName(), raw), OutboxEmail.verificationKey(u.getRole()))));
        return new AcceptedResponse(GENERIC_ACCEPTED);
    }

    // ------------------------------------------------------------------ password reset

    @Transactional
    public AcceptedResponse forgotPassword(String rawEmail) {
        users.findByEmailIgnoreCase(normalize(rawEmail)).filter(User::isActive)
                .ifPresent(u -> userTokens.issue(u, TokenPurpose.PASSWORD_RESET).ifPresent(raw -> {
                    outbox.enqueue(u, EmailCategory.ACCOUNT, templates.resetPassword(u.getFullName(), raw), null);
                    audit.log(u.getId(), "PASSWORD_RESET_REQUESTED", "USER", u.getId(), null);
                }));
        return new AcceptedResponse(GENERIC_ACCEPTED);
    }

    /** Sets the new password and ends every existing session (a thief's refresh token dies too). */
    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        User user = userTokens.consume(rawToken, TokenPurpose.PASSWORD_RESET);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.markEmailVerified(); // the reset link proved ownership of the mailbox
        sessions.revokeAll(user.getId(), RevokeReason.PASSWORD_RESET); // refresh AND access tokens die
        audit.log(user.getId(), "PASSWORD_RESET", "USER", user.getId(), null);
    }

    // ------------------------------------------------------------------ login / refresh / logout

    public static class MfaLoginRequired extends ApiException {
        public MfaLoginRequired() { super(HttpStatus.FORBIDDEN, "mfa-login-required", "Email verified. Sign in with your password and authenticator code."); }
    }

    @Transactional(noRollbackFor = {UnauthorizedException.class, ApiException.class})
    public Tokens login(String rawEmail, String password, String clientIp, String userAgent, String otp) {
        String email = normalize(rawEmail);
        if (loginAttempts.isBlocked(email, clientIp)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "too-many-attempts",
                    "Too many failed attempts. Try again in 15 minutes.") { };
        }
        User user = users.findByEmailIgnoreCase(email).orElse(null);
        // Same message for "unknown email" and "wrong password": no account enumeration.
        if (user == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            loginAttempts.recordFailure(email, clientIp);
            throw new UnauthorizedException("bad-credentials", "Invalid email or password.");
        }
        if (!user.isActive()) throw suspended();
        if (!user.isEmailVerified()) {
            // Only revealed AFTER the right password was given.
            throw new ApiException(HttpStatus.FORBIDDEN, "email-not-verified",
                    "Please confirm your e-mail address first. Check your inbox or request a new link.") { };
        }
        if (mfa.required(user)) {
            if (mfa.version(user) == null) throw new ApiException(HttpStatus.FORBIDDEN, "mfa-enrollment-required", "Contact the administrator to enroll your authenticator.") { };
            if (otp == null || otp.isBlank()) throw new ApiException(HttpStatus.FORBIDDEN, "mfa-required", "Enter the code from your authenticator.") { };
            if (!mfa.verify(user, otp)) {
                loginAttempts.recordFailure(email, clientIp);
                throw new UnauthorizedException("mfa-invalid", "Invalid or already used authenticator code.");
            }
        }
        loginAttempts.reset(email, clientIp);
        user.setLastLoginAt(clock.instant());
        return issueTokens(user, sessions.open(user.getId(), userAgent, mfa.version(user)));
    }

    /**
     * Refresh token rotation with an atomic claim.
     * <ol>
     *   <li>Unknown / expired / suspended user / revoked session → 401.</li>
     *   <li>Claim (UPDATE ... WHERE revoked_at IS NULL): exactly one concurrent caller wins and rotates.</li>
     *   <li>Loser within {@link #ROTATION_GRACE} of a ROTATED revocation → benign race: fresh access token only.</li>
     *   <li>Anything else (reuse after the grace) → the whole session is revoked, 401.</li>
     * </ol>
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public Tokens refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new UnauthorizedException("no-refresh-token", "Session expired.");
        }
        Instant now = clock.instant();
        String hash = TokenHashing.sha256(rawRefreshToken);
        // LOCK ORDER (ADR-030): session row first, token row second — the same order as every revocation, so a refresh and a
        // concurrent "revoke this device" can never wait for each other. The peek below takes no lock.
        String sid = refreshTokens.findFamilyIdByTokenHash(hash)
                .orElseThrow(() -> new UnauthorizedException("invalid-refresh-token", "Session expired."));
        UserSession session = sessions.lockSession(sid)
                .orElseThrow(() -> new UnauthorizedException("invalid-refresh-token", "Session expired."));
        RefreshToken token = refreshTokens.findByTokenHashForUpdate(hash)
                .orElseThrow(() -> new UnauthorizedException("invalid-refresh-token", "Session expired."));
        User user = token.getUser();
        if (token.isExpired(now) || !user.isActive() || !sessions.isLive(session, user.getId()) || !mfa.permits(user, session.getMfaVersion())) {
            throw new UnauthorizedException("invalid-refresh-token", "Session expired.");
        }
        RevokeReason reason = token.getRevokeReason();
        Instant revokedAt = token.getRevokedAt();
        // conditional UPDATE kept as a second safety net on top of the row lock
        if (revokedAt == null && refreshTokens.claimForRotation(token.getId(), now) == 1) {
            sessions.touch(sid);
            return issueTokens(userRef(user), sid);
        }
        boolean benignRace = reason == RevokeReason.ROTATED && revokedAt != null && revokedAt.isAfter(now.minus(ROTATION_GRACE));
        if (benignRace) {
            log.debug("Concurrent refresh within grace window for session {}", sid);
            User fresh = userRef(user);
            return new Tokens(jwtService.issueAccessToken(fresh, sid), null, fresh);
        }
        sessions.revokeSession(sid, RevokeReason.REUSE_DETECTED);
        audit.log(user.getId(), "REFRESH_TOKEN_REUSE_DETECTED", "USER", user.getId(), "session " + sid);
        throw new UnauthorizedException("refresh-token-reused", "Session revoked for security reasons.");
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null) return;
        refreshTokens.findByTokenHash(TokenHashing.sha256(rawRefreshToken))
                .ifPresent(t -> sessions.revokeSession(t.getFamilyId(), RevokeReason.LOGOUT));
    }

    /**
     * Change of password by an authenticated user. The current password is re-checked (a stolen access token alone
     * is not enough) and shares the login brute-force budget. Every OTHER session is ended; this device stays signed in.
     * A wrong current password answers 400, never 401: a 401 would make the SPA think the session expired.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public void changePassword(Long userId, String currentSessionId, String currentPassword, String newPassword, String clientIp) {
        User user = users.findById(userId).orElseThrow(() -> new UnauthorizedException("unknown-user", "Session expired."));
        if (loginAttempts.isBlocked(user.getEmail(), clientIp)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "too-many-attempts",
                    "Too many failed attempts. Try again in 15 minutes.") { };
        }
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            loginAttempts.recordFailure(user.getEmail(), clientIp);
            throw new BadRequestException("wrong-current-password", "The current password is incorrect.");
        }
        loginAttempts.reset(user.getEmail(), clientIp);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        audit.log(userId, "PASSWORD_CHANGED", "USER", userId, null);
        if (currentSessionId != null) {
            sessions.revokeOthers(userId, currentSessionId, RevokeReason.PASSWORD_CHANGED);
        } else {
            sessions.revokeAll(userId, RevokeReason.PASSWORD_CHANGED); // legacy token without sid: cannot tell which to keep
        }
    }

    @Transactional(readOnly = true)
    public MeResponse me(Long userId) {
        User user = users.findById(userId).orElseThrow(() -> new UnauthorizedException("unknown-user", "Session expired."));
        Long companyId = null;
        String companyName = null;
        String companySlug = null;
        String companyRole = null;
        boolean onboarded = true;
        if (user.getRole() == Role.RECRUITER) {
            var member = members.findByUserId(userId).orElse(null);
            if (member != null) {
                companyId = member.getCompany().getId();
                companyName = member.getCompany().getName();
                companySlug = member.getCompany().getSlug();
                companyRole = member.getMemberRole().name();
            }
        } else if (user.getRole() == Role.STUDENT) {
            onboarded = profiles.findByUserId(userId).map(p -> p.getStudyLevel() != null && p.getUniversity() != null).orElse(false);
        }
        return new MeResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole(), companyId, companyName,
                companySlug, companyRole, onboarded, user.isEmailVerified());
    }

    @org.springframework.scheduling.annotation.Scheduled(initialDelayString = "PT4M", fixedDelayString = "PT12H")
    @Transactional
    public void purgeOldRefreshTokens() {
        Instant now = clock.instant();
        sessions.purge();                                              // lock order: user_sessions first (ADR-030)
        refreshTokens.purge(now, now.minus(Duration.ofDays(30)));
    }

    /** claimForRotation() cleared the persistence context: use a managed reference for the new token's FK. */
    private User userRef(User detached) {
        return users.findById(detached.getId()).orElseThrow();
    }

    /** @param sessionId the session (= refresh family) the new tokens belong to */
    private Tokens issueTokens(User user, String sessionId) {
        String raw = TokenHashing.newToken();
        refreshTokens.save(new RefreshToken(user, TokenHashing.sha256(raw), sessionId, clock.instant().plus(props.refreshTokenTtl())));
        return new Tokens(jwtService.issueAccessToken(user, sessionId), raw, user);
    }

    private static ApiException suspended() {
        return new ApiException(HttpStatus.FORBIDDEN, "account-suspended", "This account has been suspended.") { };
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private String uniqueSlug(String name) {
        String base = Slugs.slugify(name);
        String slug = base;
        int i = 2;
        while (companies.existsBySlug(slug)) {
            slug = base + "-" + i++;
        }
        return slug;
    }
}
