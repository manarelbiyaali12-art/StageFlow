package dev.stageflow.privacy;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.stageflow.admin.AuditService;
import dev.stageflow.user.Role;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Download my data" (access / portability, GDPR-inspired). Everything returned is data the caller provided or that
 * concerns the caller. Deliberately EXCLUDED: password hash, token hashes, other people's personal data, and
 * confidential assessments written by recruiters about the user (internal notes, internal interview notes) —
 * third-party content; see PRIVACY.md. CV files themselves are downloadable in the app; only their metadata is listed.
 *
 * <p>The query set is fixed and every query is scoped by the authenticated user id (never an id from the request).</p>
 */
@Service
public class DataExportService {

    static final int FORMAT_VERSION = 1;

    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final Clock clock;

    public DataExportService(JdbcTemplate jdbc, AuditService audit, Clock clock) {
        this.jdbc = jdbc;
        this.audit = audit;
        this.clock = clock;
    }

    // The export records DATA_EXPORTED in the same transaction; it must be writable.
    @Transactional
    public Map<String, Object> export(Long userId, Role role) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("formatVersion", FORMAT_VERSION);
        out.put("generatedAt", clock.instant().toString());
        out.put("account", one("select id, email, full_name, role, status, email_verified_at, last_login_at, created_at "
                + "from users where id = ?", userId));
        out.put("notificationPreferences", rows("select email_application_updates, email_interviews, email_messages, "
                + "email_weekly_digest, updated_at from notification_preferences where user_id = ?", userId));
        out.put("activeSessions", rows("select device_label as device, created_at, last_active_at from user_sessions "
                + "where user_id = ? and revoked_at is null order by last_active_at desc", userId));
        out.put("notifications", rows("select type, title, body, link, read_at, created_at from notifications "
                + "where recipient_id = ? order by created_at", userId));
        out.put("messagesSent", rows("select m.conversation_id, m.body, m.sent_at from messages m "
                + "where m.sender_id = ? order by m.sent_at", userId));
        out.put("securityActivity", rows("select action, target_type, created_at from audit_logs "
                + "where actor_id = ? order by created_at", userId));
        if (role == Role.STUDENT) {
            out.put("profile", one("select headline, bio, university, degree, study_level, city, linkedin_url, github_url, "
                    + "portfolio_url, available_from, preferred_work_mode, preferred_type, preferred_cities, languages, "
                    + "public_profile, created_at, updated_at from student_profiles where user_id = ?", userId));
            out.put("skills", rows("select s.name as skill, ss.level from student_skills ss "
                    + "join student_profiles p on p.id = ss.student_profile_id join skills s on s.id = ss.skill_id "
                    + "where p.user_id = ? order by s.name", userId));
            out.put("resumes", rows("select r.label, r.original_filename, r.size_bytes, r.uploaded_at from resumes r "
                    + "join student_profiles p on p.id = r.student_profile_id where p.user_id = ? order by r.uploaded_at", userId));
            out.put("applications", rows("select a.id, o.title as offer, a.status, a.cover_letter, a.match_score, "
                    + "a.resume_original_filename, a.submitted_at, a.decided_at from applications a "
                    + "join student_profiles p on p.id = a.student_profile_id join internship_offers o on o.id = a.offer_id "
                    + "where p.user_id = ? order by a.submitted_at", userId));
            out.put("applicationStatusHistory", rows("select h.application_id, h.from_status, h.to_status, h.changed_at "
                    + "from application_status_history h join applications a on a.id = h.application_id "
                    + "join student_profiles p on p.id = a.student_profile_id where p.user_id = ? order by h.changed_at", userId));
            out.put("interviews", rows("select i.application_id, i.scheduled_at, i.duration_minutes, i.mode, i.location, "
                    + "i.meeting_url, i.instructions, i.status, i.student_message from interviews i "
                    + "join applications a on a.id = i.application_id join student_profiles p on p.id = a.student_profile_id "
                    + "where p.user_id = ? order by i.scheduled_at", userId));
            out.put("favorites", rows("select o.title as offer, f.created_at from favorites f "
                    + "join student_profiles p on p.id = f.student_profile_id join internship_offers o on o.id = f.offer_id "
                    + "where p.user_id = ? order by f.created_at", userId));
        } else if (role == Role.RECRUITER) {
            out.put("companyMemberships", rows("select c.name as company, m.member_role, m.job_title, m.joined_at "
                    + "from company_members m join companies c on c.id = m.company_id where m.user_id = ?", userId));
        }
        out.put("notIncluded", List.of(
                "Password hash and token hashes (security secrets)",
                "Confidential notes written by recruiters about you (third-party content)",
                "Personal data of other people, including the other side of your conversations",
                "The CV files themselves (download them from your profile)"));
        audit.log(userId, "DATA_EXPORTED", "USER", userId, null);
        return out;
    }

    private Map<String, Object> one(String sql, Object... args) {
        List<Map<String, Object>> r = rows(sql, args);
        return r.isEmpty() ? Map.of() : r.getFirst();
    }

    private List<Map<String, Object>> rows(String sql, Object... args) {
        return PrivacyJdbc.rows(jdbc, sql, args);
    }
}
