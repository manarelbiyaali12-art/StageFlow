package dev.stageflow.company;

import java.time.Duration;
import java.time.Instant;

import dev.stageflow.user.User;
import jakarta.persistence.*;

@Entity
@Table(name = "company_invitations")
public class CompanyInvitation {

    public static final Duration TTL = Duration.ofDays(7);

    public enum Status { PENDING, ACCEPTED, REVOKED, EXPIRED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id")
    private Company company;

    @Column(nullable = false, length = 190) private String email;
    @Enumerated(EnumType.STRING) @Column(name = "member_role", nullable = false) private CompanyMember.MemberRole memberRole;
    @Column(name = "token_hash", nullable = false, unique = true, length = 64) private String tokenHash;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invited_by_id")
    private User invitedBy;

    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "accepted_at") private Instant acceptedAt;
    @Column(name = "revoked_at") private Instant revokedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected CompanyInvitation() { }

    public CompanyInvitation(Company company, String email, CompanyMember.MemberRole role, String tokenHash, User invitedBy, Instant now) {
        this.company = company;
        this.email = email;
        this.memberRole = role;
        this.tokenHash = tokenHash;
        this.invitedBy = invitedBy;
        this.createdAt = now;
        this.expiresAt = now.plus(TTL);
    }

    public Status status(Instant now) {
        if (acceptedAt != null) return Status.ACCEPTED;
        if (revokedAt != null) return Status.REVOKED;
        if (!expiresAt.isAfter(now)) return Status.EXPIRED;
        return Status.PENDING;
    }

    public void accept(Instant now) { this.acceptedAt = now; }
    public void revoke(Instant now) { this.revokedAt = now; }

    public Long getId() { return id; }
    public Company getCompany() { return company; }
    public String getEmail() { return email; }
    public CompanyMember.MemberRole getMemberRole() { return memberRole; }
    public User getInvitedBy() { return invitedBy; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
}
