-- =====================================================================
-- V5 — Recruiting teams: invitations by e-mail.
-- company_members (V1) already models N recruiters per company with OWNER/MEMBER:
-- we reuse it instead of duplicating the model.
-- =====================================================================
CREATE TABLE company_invitations (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    company_id    BIGINT       NOT NULL,
    email         VARCHAR(190) NOT NULL,
    member_role   VARCHAR(20)  NOT NULL,
    token_hash    CHAR(64)     NOT NULL,
    invited_by_id BIGINT       NULL,
    expires_at    DATETIME(6)  NOT NULL,
    accepted_at   DATETIME(6)  NULL,
    revoked_at    DATETIME(6)  NULL,
    created_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_company_invitations_token UNIQUE (token_hash),
    CONSTRAINT fk_invitations_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE,
    CONSTRAINT fk_invitations_invited_by FOREIGN KEY (invited_by_id) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT ck_invitations_role CHECK (member_role IN ('OWNER', 'MEMBER'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE INDEX ix_invitations_company_email ON company_invitations (company_id, email);
