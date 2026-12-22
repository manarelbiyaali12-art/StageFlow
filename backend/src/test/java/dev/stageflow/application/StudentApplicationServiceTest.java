package dev.stageflow.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import dev.stageflow.application.ApplicationDtos.ApplyRequest;
import dev.stageflow.company.CompanyMemberRepository;
import dev.stageflow.interview.InterviewRepository;
import dev.stageflow.internship.InternshipOffer;
import dev.stageflow.internship.InternshipOfferRepository;
import dev.stageflow.internship.OfferStatus;
import dev.stageflow.matching.MatchingEngine;
import dev.stageflow.messaging.ConversationRepository;
import dev.stageflow.notification.NotificationService;
import dev.stageflow.shared.exception.BusinessRuleException;
import dev.stageflow.shared.exception.ConflictException;
import dev.stageflow.student.FileStorageService;
import dev.stageflow.student.ResumeService;
import dev.stageflow.student.StudentProfile;
import dev.stageflow.student.StudentProfileLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Spy;

/** Unit tests: the service is isolated from the DB with Mockito mocks (Arrange / Act / Assert). */
@ExtendWith(MockitoExtension.class)
class StudentApplicationServiceTest {

    @Mock ApplicationRepository applications;
    @Mock ApplicationStatusHistoryRepository history;
    @Mock InternshipOfferRepository offers;
    @Mock StudentProfileLoader profiles;
    @Mock ResumeService resumes;
    @Mock FileStorageService storage;
    @Mock MatchingEngine matching;
    @Mock NotificationService notifications;
    @Mock CompanyMemberRepository members;
    @Mock InterviewRepository interviews;
    @Mock ConversationRepository conversations;
    @Mock ApplicationViews views;
    @Spy Clock clock = Clock.fixed(Instant.parse("2026-11-27T10:00:00Z"), ZoneOffset.UTC);

    @InjectMocks StudentApplicationService service;

    private StudentProfile student;
    private final LocalDate today = LocalDate.of(2026, 11, 27);

    @BeforeEach
    void setUp() throws Exception {
        student = new StudentProfile(null);
        setId(student, 7L);
        when(profiles.withSkills(1L)).thenReturn(student);
    }

    @Test
    void rejectsDuplicateApplication() throws Exception {
        // Arrange
        InternshipOffer offer = publishedOffer(today.plusDays(5));
        when(offers.findWithCompanyById(42L)).thenReturn(Optional.of(offer));
        when(applications.existsByOfferIdAndStudentId(42L, 7L)).thenReturn(true);
        // Act + Assert
        assertThatThrownBy(() -> service.apply(1L, 42L, new ApplyRequest(null, null)))
                .isInstanceOf(ConflictException.class).hasMessageContaining("already applied");
        verify(applications, never()).save(any());
    }

    @Test
    void rejectsExpiredOffer() throws Exception {
        InternshipOffer offer = publishedOffer(today.plusDays(1));
        offer.setDeadline(today.minusDays(1)); // deadline passed after publication
        when(offers.findWithCompanyById(42L)).thenReturn(Optional.of(offer));
        assertThatThrownBy(() -> service.apply(1L, 42L, new ApplyRequest(null, null)))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("no longer accepting");
        verifyNoInteractions(history, notifications);
    }

    @Test
    void rejectsPausedOffer() throws Exception {
        InternshipOffer offer = publishedOffer(today.plusDays(5));
        offer.transitionTo(OfferStatus.PAUSED, today);
        when(offers.findWithCompanyById(42L)).thenReturn(Optional.of(offer));
        assertThatThrownBy(() -> service.apply(1L, 42L, new ApplyRequest(null, null))).isInstanceOf(BusinessRuleException.class);
    }

    private InternshipOffer publishedOffer(LocalDate deadline) throws Exception {
        InternshipOffer o = new InternshipOffer(null, null);
        setId(o, 42L);
        o.setDeadline(deadline);
        o.transitionTo(OfferStatus.PUBLISHED, today);
        return o;
    }

    private static void setId(Object entity, Long id) throws Exception {
        Field f = entity.getClass().getDeclaredField("id");
        f.setAccessible(true);
        f.set(entity, id);
    }
}
