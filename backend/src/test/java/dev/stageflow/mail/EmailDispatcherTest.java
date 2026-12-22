package dev.stageflow.mail;

import dev.stageflow.config.AppProperties;
import dev.stageflow.user.Role;
import org.springframework.test.util.ReflectionTestUtils;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Outbox dispatcher: success, retry with backoff, give-up, and "never send twice". */
class EmailDispatcherTest {

    private final OutboxEmailRepository repo = mock(OutboxEmailRepository.class);
    private final JavaMailSender sender = mock(JavaMailSender.class);
    @SuppressWarnings("unchecked")
    private final ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
    /** Runs the callback directly (the transaction boundary itself is Spring's job, tested in the integration tests). */
    private final TransactionTemplate tx = new TransactionTemplate() {
        @Override
        public <T> T execute(TransactionCallback<T> action) {
            return action.doInTransaction(null);
        }
    };
    private OutboxEmail email;

    @Test
    void restrictedDeliveryOnlyExtendsToNewStudentAndRecruiterVerifications() {
        EmailDispatcher d = dispatcher(true);
        ReflectionTestUtils.setField(d, "restricted", true);
        ReflectionTestUtils.setField(d, "since", 1L);
        ReflectionTestUtils.setField(d, "allowed", "owner@example.test");
        when(repo.findById(1L)).thenAnswer(i -> Optional.of(email));
        assertThat(OutboxEmail.verificationKey(Role.ADMIN)).isNull();
        for (Role role : List.of(Role.STUDENT, Role.RECRUITER)) {
            String key = OutboxEmail.verificationKey(role);
            assertThat(key).isNotEqualTo(OutboxEmail.verificationKey(role));
            email = signup(key);
            d.dispatchDue();
            assertThat(email.getStatus()).isEqualTo(OutboxEmail.Status.SENT);
        }
        email = signup(null);
        d.dispatchDue();
        assertThat(email.getStatus()).isEqualTo(OutboxEmail.Status.FAILED);
        ReflectionTestUtils.setField(d, "since", System.currentTimeMillis() + 60000);
        email = signup(OutboxEmail.verificationKey(Role.STUDENT));
        d.dispatchDue();
        assertThat(email.getStatus()).isEqualTo(OutboxEmail.Status.FAILED);
        verify(sender, times(2)).send(any(MimeMessage.class));
    }

    private OutboxEmail signup(String key) {
        return new OutboxEmail(7L, "new@example.test", EmailCategory.ACCOUNT,
                new EmailMessage("Verify", "text", "<p>html</p>"), key);
    }

    @BeforeEach
    void setUp() {
        email = new OutboxEmail(7L, "amina@example.test", EmailCategory.ACCOUNT, new EmailMessage("Subject", "text", "<p>html</p>"), null);
        when(provider.getIfAvailable()).thenReturn(sender);
        when(sender.createMimeMessage()).thenAnswer(i -> new MimeMessage(Session.getInstance(new Properties())));
        when(repo.findDueIds(any(), any())).thenReturn(List.of(1L));
        when(repo.findById(1L)).thenReturn(Optional.of(email));
        // The dispatcher only sends what it successfully claimed (lease, v1.2.0+). An unstubbed mock returns 0 = "claim lost".
        when(repo.claim(eq(1L), any(), any())).thenReturn(1);
    }

    private EmailDispatcher dispatcher(boolean enabled) {
        return new EmailDispatcher(repo, provider, new AppProperties("https://app.test", "StageFlow <no-reply@app.test>", enabled), tx);
    }

    @Test
    void sendsADueEmailAndMarksItSent() throws Exception {
        dispatcher(true).dispatchDue();

        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(sender).send(sent.capture());
        assertThat(sent.getValue().getSubject()).isEqualTo("Subject");
        assertThat(sent.getValue().getAllRecipients()[0].toString()).isEqualTo("amina@example.test");
        assertThat(email.getStatus()).isEqualTo(OutboxEmail.Status.SENT);
        assertThat(email.getSentAt()).isNotNull();
    }

    @Test
    void anSmtpFailureSchedulesARetryInsteadOfLosingTheEmail() {
        doThrow(new MailSendException("connection refused")).when(sender).send(any(MimeMessage.class));

        dispatcher(true).dispatchDue();

        assertThat(email.getStatus()).isEqualTo(OutboxEmail.Status.PENDING);
        assertThat(email.getAttempts()).isEqualTo(1);
        assertThat(email.getLastError()).isEqualTo("MailSendException");
        assertThat(email.getLastError()).doesNotContain("connection refused", "amina@example.test");
    }

    @Test
    void backoffGrowsThenGivesUpAfterFiveAttempts() {
        long[] expectedMinutes = {1, 5, 30, 120};
        for (long minutes : expectedMinutes) {
            Instant before = Instant.now();
            email.markFailed("boom");
            assertThat(email.getStatus()).isEqualTo(OutboxEmail.Status.PENDING);
            assertThat(email.getNextAttemptAt()).isCloseTo(before.plus(Duration.ofMinutes(minutes)), within(Duration.ofSeconds(5)));
        }
        email.markFailed("boom");
        assertThat(email.getStatus()).isEqualTo(OutboxEmail.Status.FAILED);
        assertThat(email.getAttempts()).isEqualTo(5);
    }

    @Test
    void anAlreadySentEmailIsNeverSentTwice() {
        email.markSent();
        // In production the guarded UPDATE in claim() matches only PENDING rows, so a SENT e-mail yields 0.
        when(repo.claim(eq(1L), any(), any())).thenReturn(0);
        dispatcher(true).dispatchDue();
        verify(sender, never()).send(any(MimeMessage.class));
    }

    @Test
    void anEmailClaimedByAnotherDispatcherIsNotSentByThisOne() {
        when(repo.claim(eq(1L), any(), any())).thenReturn(0);
        dispatcher(true).dispatchDue();
        verify(sender, never()).send(any(MimeMessage.class));
        assertThat(email.getStatus()).isEqualTo(OutboxEmail.Status.PENDING);
    }

    @Test
    void doesNothingWhenDispatchIsDisabledOrNoSmtpIsConfigured() {
        dispatcher(false).dispatchDue();
        when(provider.getIfAvailable()).thenReturn(null);
        dispatcher(true).dispatchDue();
        verify(repo, never()).findDueIds(any(), any());
        verifyNoInteractions(sender);
    }

    @Test
    void logsNeverContainTheFullAddress() {
        assertThat(EmailDispatcher.mask("amina@example.test")).isEqualTo("a***@example.test");
        assertThat(EmailDispatcher.mask("a@b.c")).isEqualTo("***");
    }
}
