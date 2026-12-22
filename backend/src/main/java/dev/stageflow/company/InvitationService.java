package dev.stageflow.company;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import dev.stageflow.admin.AuditService;
import dev.stageflow.auth.SessionService;
import dev.stageflow.auth.RevokeReason;
import dev.stageflow.mail.EmailCategory;
import dev.stageflow.mail.EmailOutboxService;
import dev.stageflow.mail.EmailTemplates;
import dev.stageflow.security.TokenHashing;
import dev.stageflow.shared.exception.BadRequestException;
import dev.stageflow.shared.exception.BusinessRuleException;
import dev.stageflow.shared.exception.ConflictException;
import dev.stageflow.shared.exception.NotFoundException;
import dev.stageflow.user.Role;
import dev.stageflow.user.User;
import dev.stageflow.user.UserRepository;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Recruiting team management. Every operation is scoped to the caller's company (strict isolation):
 * an owner of company A can never see or touch members/invitations of company B (404).
 */
@Service
public class InvitationService {

    public record InviteRequest(@NotBlank @Email @Size(max = 190) String email, @NotNull CompanyMember.MemberRole role) { }

    public record InvitationDto(Long id, String email, CompanyMember.MemberRole role, String status, String invitedBy,
                                Instant createdAt, Instant expiresAt) { }

    public record MemberDto(Long id, Long userId, String fullName, String email, String jobTitle, CompanyMember.MemberRole role,
                            Instant joinedAt, boolean you) { }

    public record TeamDto(List<MemberDto> members, List<InvitationDto> invitations, boolean canManage) { }

    public record InvitationPreview(String companyName, String email, CompanyMember.MemberRole role, String status, boolean accountExists) { }

    private final CompanyInvitationRepository invitations;
    private final CompanyMemberRepository members;
    private final UserRepository users;
    private final RecruiterContext recruiter;
    private final SessionService sessions;
    private final EmailOutboxService outbox;
    private final EmailTemplates templates;
    private final AuditService audit;
    private final Clock clock;

    public InvitationService(CompanyInvitationRepository invitations, CompanyMemberRepository members, UserRepository users,
                             RecruiterContext recruiter, SessionService sessions, EmailOutboxService outbox,
                             EmailTemplates templates, AuditService audit, Clock clock) {
        this.invitations = invitations;
        this.members = members;
        this.users = users;
        this.recruiter = recruiter;
        this.sessions = sessions;
        this.outbox = outbox;
        this.templates = templates;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public TeamDto team(Long userId) {
        CompanyMember me = recruiter.membership(userId);
        Long companyId = me.getCompany().getId();
        Instant now = clock.instant();
        List<MemberDto> m = members.findByCompanyId(companyId).stream()
                .map(cm -> new MemberDto(cm.getId(), cm.getUser().getId(), cm.getUser().getFullName(), cm.getUser().getEmail(),
                        cm.getJobTitle(), cm.getMemberRole(), cm.getJoinedAt(), cm.getUser().getId().equals(userId))).toList();
        List<InvitationDto> inv = me.isOwner()
                ? invitations.findByCompanyIdOrderByCreatedAtDesc(companyId).stream().map(i -> toDto(i, now)).toList()
                : List.of();
        return new TeamDto(m, inv, me.isOwner());
    }

    @Transactional
    public InvitationDto invite(Long userId, InviteRequest req) {
        CompanyMember owner = recruiter.owner(userId);
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        users.findByEmailIgnoreCase(email).ifPresent(u -> {
            if (u.getRole() != Role.RECRUITER) throw new ConflictException("not-a-recruiter-account", "This e-mail belongs to a non-recruiter account.");
            if (members.existsByUserId(u.getId())) throw new ConflictException("already-member", "This recruiter already belongs to a company.");
        });
        Instant now = clock.instant();
        // re-inviting replaces the previous pending invitation (old link stops working)
        invitations.findByCompanyIdAndEmailIgnoreCaseAndAcceptedAtIsNullAndRevokedAtIsNull(owner.getCompany().getId(), email)
                .forEach(i -> i.revoke(now));
        String raw = TokenHashing.newToken();
        CompanyInvitation inv = invitations.save(new CompanyInvitation(owner.getCompany(), email, req.role(), TokenHashing.sha256(raw),
                owner.getUser(), now));
        outbox.enqueue(null, email, EmailCategory.ACCOUNT,
                templates.invitation(owner.getCompany().getName(), owner.getUser().getFullName(), raw), null);
        audit.log(userId, "TEAM_INVITATION_SENT", "COMPANY", owner.getCompany().getId(), email + " as " + req.role());
        return toDto(inv, now);
    }

    @Transactional
    public void revoke(Long userId, Long invitationId) {
        CompanyMember owner = recruiter.owner(userId);
        CompanyInvitation inv = invitations.findByIdAndCompanyId(invitationId, owner.getCompany().getId())
                .orElseThrow(() -> new NotFoundException("Invitation not found."));
        Instant now = clock.instant();
        if (inv.status(now) != CompanyInvitation.Status.PENDING) {
            throw new BusinessRuleException("invitation-not-pending", "Only pending invitations can be revoked.");
        }
        inv.revoke(now);
        audit.log(userId, "TEAM_INVITATION_REVOKED", "COMPANY", owner.getCompany().getId(), inv.getEmail());
    }

    @Transactional(readOnly = true)
    public InvitationPreview preview(String rawToken) {
        CompanyInvitation inv = load(rawToken);
        return new InvitationPreview(inv.getCompany().getName(), inv.getEmail(), inv.getMemberRole(),
                inv.status(clock.instant()).name(), users.existsByEmailIgnoreCase(inv.getEmail()));
    }

    /** An already-registered recruiter (logged in) accepts. The account e-mail must match the invitation. */
    @Transactional
    public void acceptForExistingUser(String rawToken, Long userId) {
        User user = users.findById(userId).orElseThrow();
        CompanyInvitation inv = loadPending(rawToken);
        if (!inv.getEmail().equalsIgnoreCase(user.getEmail())) {
            throw new BusinessRuleException("invitation-email-mismatch", "This invitation was sent to another e-mail address.");
        }
        if (user.getRole() != Role.RECRUITER) throw new BusinessRuleException("not-a-recruiter-account", "Only recruiter accounts can join a company.");
        if (members.existsByUserId(userId)) throw new ConflictException("already-member", "You already belong to a company.");
        join(inv, user);
    }

    /** Called during registration with an invitation token (the new account uses the invited e-mail). */
    @Transactional
    public void acceptForNewUser(String rawToken, User newUser) {
        CompanyInvitation inv = loadPending(rawToken);
        if (!inv.getEmail().equalsIgnoreCase(newUser.getEmail())) {
            throw new BusinessRuleException("invitation-email-mismatch", "Register with the e-mail address the invitation was sent to.");
        }
        join(inv, newUser);
    }

    @Transactional
    public MemberDto changeRole(Long userId, Long memberId, CompanyMember.MemberRole role) {
        CompanyMember owner = recruiter.owner(userId);
        CompanyMember m = members.findByIdAndCompanyId(memberId, owner.getCompany().getId())
                .orElseThrow(() -> new NotFoundException("Member not found."));
        if (m.isOwner() && role == CompanyMember.MemberRole.MEMBER
                && members.countByCompanyIdAndMemberRole(owner.getCompany().getId(), CompanyMember.MemberRole.OWNER) <= 1) {
            throw new BusinessRuleException("last-owner", "A company must keep at least one owner.");
        }
        m.setMemberRole(role);
        audit.log(userId, "TEAM_ROLE_CHANGED", "COMPANY", owner.getCompany().getId(), m.getUser().getEmail() + " -> " + role);
        return new MemberDto(m.getId(), m.getUser().getId(), m.getUser().getFullName(), m.getUser().getEmail(), m.getJobTitle(),
                m.getMemberRole(), m.getJoinedAt(), m.getUser().getId().equals(userId));
    }

    /** Removes a recruiter from the company and ends their sessions immediately. */
    @Transactional
    public void removeMember(Long userId, Long memberId) {
        CompanyMember owner = recruiter.owner(userId);
        CompanyMember m = members.findByIdAndCompanyId(memberId, owner.getCompany().getId())
                .orElseThrow(() -> new NotFoundException("Member not found."));
        if (m.isOwner() && members.countByCompanyIdAndMemberRole(owner.getCompany().getId(), CompanyMember.MemberRole.OWNER) <= 1) {
            throw new BusinessRuleException("last-owner", "A company must keep at least one owner.");
        }
        members.delete(m);
        sessions.revokeAll(m.getUser().getId(), RevokeReason.MEMBERSHIP_REMOVED);
        audit.log(userId, "TEAM_MEMBER_REMOVED", "COMPANY", owner.getCompany().getId(), m.getUser().getEmail());
    }

    private void join(CompanyInvitation inv, User user) {
        inv.accept(clock.instant());
        members.save(new CompanyMember(inv.getCompany(), user, inv.getMemberRole(), null));
        audit.log(user.getId(), "TEAM_INVITATION_ACCEPTED", "COMPANY", inv.getCompany().getId(), user.getEmail());
    }

    private CompanyInvitation loadPending(String raw) {
        CompanyInvitation inv = load(raw);
        if (inv.status(clock.instant()) != CompanyInvitation.Status.PENDING) {
            throw new BadRequestException("invalid-or-expired-token", "This invitation is no longer valid.");
        }
        return inv;
    }

    private CompanyInvitation load(String raw) {
        if (raw == null || raw.isBlank()) throw new BadRequestException("invalid-or-expired-token", "This invitation is no longer valid.");
        return invitations.findByTokenHash(TokenHashing.sha256(raw))
                .orElseThrow(() -> new BadRequestException("invalid-or-expired-token", "This invitation is no longer valid."));
    }

    private InvitationDto toDto(CompanyInvitation i, Instant now) {
        return new InvitationDto(i.getId(), i.getEmail(), i.getMemberRole(), i.status(now).name(),
                i.getInvitedBy() == null ? null : i.getInvitedBy().getFullName(), i.getCreatedAt(), i.getExpiresAt());
    }
}
