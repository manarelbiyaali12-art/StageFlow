package dev.stageflow.mail;

/** Category of an e-mail; drives user preferences (account e-mails can never be disabled). */
public enum EmailCategory {
    ACCOUNT,              // verification, password reset, invitations — always sent
    APPLICATION_UPDATES,  // new application, status changes
    INTERVIEWS,           // invitations, changes, reminders
    MESSAGES,             // new message digest
    WEEKLY_DIGEST         // opt-in weekly opportunities
}
