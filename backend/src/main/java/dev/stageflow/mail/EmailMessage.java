package dev.stageflow.mail;

/** A rendered e-mail (plain-text alternative + HTML). */
public record EmailMessage(String subject, String text, String html) { }
