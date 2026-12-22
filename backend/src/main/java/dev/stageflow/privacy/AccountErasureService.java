package dev.stageflow.privacy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import dev.stageflow.admin.AuditService;
import dev.stageflow.auth.RevokeReason;
import dev.stageflow.auth.SessionService;
import dev.stageflow.security.LoginAttemptService;
import dev.stageflow.shared.exception.ApiException;
import dev.stageflow.shared.exception.BadRequestException;
import dev.stageflow.shared.exception.ConflictException;
import dev.stageflow.shared.exception.NotFoundException;
import dev.stageflow.student.FileStorageService;
import dev.stageflow.user.Role;
import dev.stageflow.user.User;
import dev.stageflow.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Account deletion = request (password re-checked) → grace period (cancellable) → irreversible anonymisation.
 *
 * <p>Anonymisation keeps the rows other users rely on (a recruiter's pipeline, statistics, conversation structure)
 * but removes the person: e-mail, name, profile, CVs (database AND files), cover letters, messages text, notifications,
 * tokens, sessions, queued e-mails. Audit-log rows are kept (they hold ids and action names, not content) until the
 * retention job removes them. Files are deleted only AFTER the transaction commits, so a rollback never leaves a database
 * row pointing to a file that is already gone.</p>
 */
@Service
public class AccountErasureService {

    private static final Logger log = LoggerFactory.getLogger(AccountErasureService.class);
    static final String DELETED_MESSAGE_BODY = "[deleted]";

    public record DeletionStatus(boolean requested, Instant requestedAt, Instant scheduledAt) { }

    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final SessionService sessions;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptService loginAttempts;
    private final FileStorageService files;
    private final AuditService audit;
    private final PrivacyProperties props;
    private final Clock clock;

    public AccountErasureService(JdbcTemplate jdbc, UserRepository users, SessionService sessions, PasswordEncoder passwordEncoder,
                                 LoginAttemptService loginAttempts, FileStorageService files, AuditService audit,
                                 PrivacyProperties props, Clock clock) {
        this.jdbc = jdbc;
        this.users = users;
        this.sessions = sessions;
        this.passwordEncoder = passwordEncoder;
        this.loginAttempts = loginAttempts;
        this.files = files;
        this.audit = audit;
        this.props = props;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DeletionStatus status(Long userId) {
        return PrivacyJdbc.rows(jdbc, "select deletion_requested_at, deletion_scheduled_at from users where id = ?", userId).stream()
                .findFirst()
                .map(r -> new DeletionStatus(r.get("deletion_scheduled_at") != null,
                        parse(r.get("deletion_requested_at")), parse(r.get("deletion_scheduled_at"))))
                .orElse(new DeletionStatus(false, null, null));
    }

    @Transactional(noRollbackFor = ApiException.class)
    public DeletionStatus requestDeletion(Long userId, String password, String clientIp) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("user-not-found", "User not found."));
        if (user.getRole() == Role.ADMIN) {
            throw new ConflictException("admin-cannot-delete", "Administrator accounts cannot be deleted from the app.");
        }
        if (loginAttempts.isBlocked(user.getEmail(), clientIp)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "too-many-attempts", "Too many failed attempts. Try again in 15 minutes.") { };
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            loginAttempts.recordFailure(user.getEmail(), clientIp);
            throw new BadRequestException("wrong-current-password", "The current password is incorrect.");
        }
        loginAttempts.reset(user.getEmail(), clientIp);
        if (user.getRole() == Role.RECRUITER && isSoleOwnerOfCompanyWithOtherMembers(userId)) {
            throw new ConflictException("last-company-owner", "You are the only owner of your company: appoint another owner first.");
        }
        Instant now = clock.instant();
        Instant scheduled = now.plus(Duration.ofDays(props.deletionGraceDays()));
        jdbc.update("update users set deletion_requested_at = ?, deletion_scheduled_at = ? where id = ? and anonymized_at is null",
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(scheduled), userId);
        audit.log(userId, "ACCOUNT_DELETION_REQUESTED", "USER", userId, "grace " + props.deletionGraceDays() + " days");
        return new DeletionStatus(true, now, scheduled);
    }

    @Transactional
    public void cancelDeletion(Long userId) {
        int n = jdbc.update("update users set deletion_requested_at = null, deletion_scheduled_at = null "
                + "where id = ? and anonymized_at is null and deletion_scheduled_at is not null", userId);
        if (n > 0) audit.log(userId, "ACCOUNT_DELETION_CANCELLED", "USER", userId, null);
    }

    /** Ids whose grace period is over. The scheduler anonymises them one by one, each in its own transaction. */
    @Transactional(readOnly = true)
    public List<Long> dueForAnonymisation() {
        return jdbc.queryForList("select id from users where deletion_scheduled_at is not null and deletion_scheduled_at <= ? "
                + "and anonymized_at is null order by deletion_scheduled_at limit 100", Long.class, java.sql.Timestamp.from(clock.instant()));
    }

    /** Irreversible. Idempotent: an already-anonymised account is left alone. */
    @Transactional
    public void anonymize(Long userId) {
        Optional<String> oldEmail = jdbc.query("select email from users where id = ? and anonymized_at is null",
                (rs, i) -> rs.getString(1), userId).stream().findFirst();
        if (oldEmail.isEmpty()) return;
        Instant now = clock.instant();
        java.sql.Timestamp ts = java.sql.Timestamp.from(now);

        // LOCK ORDER (ADR-030): sessions/tokens first, then everything else. Also closes realtime streams after commit.
        sessions.revokeAll(userId, RevokeReason.ACCOUNT_DELETED);

        Set<String> fileKeys = new HashSet<>(jdbc.queryForList(
                "select r.storage_key from resumes r join student_profiles p on p.id = r.student_profile_id where p.user_id = ?", String.class, userId));
        fileKeys.addAll(jdbc.queryForList("select a.resume_storage_key from applications a join student_profiles p on p.id = a.student_profile_id "
                + "where p.user_id = ? and a.resume_storage_key is not null", String.class, userId));

        // student data
        jdbc.update("delete r from resumes r join student_profiles p on p.id = r.student_profile_id where p.user_id = ?", userId);
        jdbc.update("update applications a join student_profiles p on p.id = a.student_profile_id "
                + "set a.cover_letter = null, a.resume_storage_key = null, a.resume_original_filename = null where p.user_id = ?", userId);
        jdbc.update("update interviews i join applications a on a.id = i.application_id join student_profiles p on p.id = a.student_profile_id "
                + "set i.student_message = null where p.user_id = ?", userId);
        jdbc.update("delete f from favorites f join student_profiles p on p.id = f.student_profile_id where p.user_id = ?", userId);
        jdbc.update("delete ss from student_skills ss join student_profiles p on p.id = ss.student_profile_id where p.user_id = ?", userId);
        jdbc.update("update student_profiles set headline = null, bio = null, university = null, degree = null, study_level = null, "
                + "domain_category_id = null, city = null, linkedin_url = null, github_url = null, portfolio_url = null, "
                + "available_from = null, preferred_work_mode = null, preferred_type = null, preferred_cities = null, "
                + "languages = null, public_profile = false, updated_at = ? where user_id = ?", ts, userId);

        // content written by the user, personal side-data, queued e-mails
        jdbc.update("update messages set body = ? where sender_id = ?", DELETED_MESSAGE_BODY, userId);
        jdbc.update("delete from notifications where recipient_id = ?", userId);
        jdbc.update("delete from notification_preferences where user_id = ?", userId);
        jdbc.update("delete from user_tokens where user_id = ?", userId);
        jdbc.update("delete from email_outbox where recipient_id = ? or recipient_email = ?", userId, oldEmail.get());
        jdbc.update("delete from company_invitations where email = ?", oldEmail.get());
        // a company keeps working: its sole remaining owner row is kept (under the placeholder identity)
        jdbc.update("delete m from company_members m where m.user_id = ? and not (m.member_role = 'OWNER' and "
                + "(select count(*) from (select company_id, member_role from company_members) x "
                + "where x.company_id = m.company_id and x.member_role = 'OWNER') <= 1)", userId);

        // the account itself: unique placeholder e-mail, unusable password hash, suspended (cannot sign in)
        jdbc.update("update users set email = concat('deleted-', id, '@deleted.invalid'), full_name = 'Deleted user', "
                + "password_hash = '!', status = 'SUSPENDED', deletion_scheduled_at = null, anonymized_at = ?, updated_at = ? where id = ?", ts, ts, userId);
        audit.log(userId, "ACCOUNT_ANONYMIZED", "USER", userId, null);

        // files only after a successful commit
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                for (String key : fileKeys) {
                    try {
                        files.delete(key);
                    } catch (RuntimeException e) {
                        log.warn("Could not delete file {} of anonymised user {}", key, userId);
                    }
                }
            }
        });
    }

    private boolean isSoleOwnerOfCompanyWithOtherMembers(Long userId) {
        Integer n = jdbc.queryForObject("select count(*) from company_members m where m.user_id = ? and m.member_role = 'OWNER' "
                + "and (select count(*) from company_members o where o.company_id = m.company_id and o.member_role = 'OWNER') = 1 "
                + "and (select count(*) from company_members a where a.company_id = m.company_id) > 1", Integer.class, userId);
        return n != null && n > 0;
    }

    private static Instant parse(Object iso) { return iso == null ? null : Instant.parse(iso.toString()); }
}
