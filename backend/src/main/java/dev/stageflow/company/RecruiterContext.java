package dev.stageflow.company;

import dev.stageflow.shared.exception.ForbiddenException;
import org.springframework.stereotype.Component;

/** Resolves "which company does this recruiter act for?" — the basis of every recruiter ownership check. */
@Component
public class RecruiterContext {

    private final CompanyMemberRepository members;

    public RecruiterContext(CompanyMemberRepository members) {
        this.members = members;
    }

    public CompanyMember membership(Long userId) {
        return members.findByUserId(userId)
                .orElseThrow(() -> new ForbiddenException("no-company", "Your account is not attached to a company."));
    }

    /** Team management and the company profile are reserved to OWNERs; offers & candidates are open to every member. */
    public CompanyMember owner(Long userId) {
        CompanyMember m = membership(userId);
        if (!m.isOwner()) {
            throw new ForbiddenException("owner-required", "Only company owners can do this.");
        }
        return m;
    }

    public Long companyId(Long userId) {
        return membership(userId).getCompany().getId();
    }
}
