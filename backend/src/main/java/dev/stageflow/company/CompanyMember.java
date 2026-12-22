package dev.stageflow.company;

import java.time.Instant;

import dev.stageflow.user.User;
import jakarta.persistence.*;

@Entity
@Table(name = "company_members")
public class CompanyMember {

    public enum MemberRole { OWNER, MEMBER }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id")
    private Company company;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "member_role", nullable = false)
    private MemberRole memberRole;

    @Column(name = "job_title")
    private String jobTitle;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    protected CompanyMember() { }

    public CompanyMember(Company company, User user, MemberRole memberRole, String jobTitle) {
        this.company = company;
        this.user = user;
        this.memberRole = memberRole;
        this.jobTitle = jobTitle;
        this.joinedAt = Instant.now();
    }

    public boolean isOwner() { return memberRole == MemberRole.OWNER; }
    public void setMemberRole(MemberRole memberRole) { this.memberRole = memberRole; }

    public Long getId() { return id; }
    public Company getCompany() { return company; }
    public User getUser() { return user; }
    public MemberRole getMemberRole() { return memberRole; }
    public String getJobTitle() { return jobTitle; }
    public Instant getJoinedAt() { return joinedAt; }
}
