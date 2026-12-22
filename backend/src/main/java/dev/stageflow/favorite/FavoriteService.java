package dev.stageflow.favorite;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import dev.stageflow.internship.InternshipOffer;
import dev.stageflow.internship.InternshipOfferRepository;
import dev.stageflow.internship.OfferDtos.OfferCard;
import dev.stageflow.notification.NotificationRepository;
import dev.stageflow.notification.NotificationService;
import dev.stageflow.notification.NotificationType;
import dev.stageflow.shared.exception.NotFoundException;
import dev.stageflow.student.StudentProfile;
import dev.stageflow.student.StudentProfileLoader;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FavoriteService {

    public record FavoriteDto(Long id, OfferCard offer, boolean open, long daysLeft, java.time.Instant savedAt) { }

    private final FavoriteRepository favorites;
    private final InternshipOfferRepository offers;
    private final StudentProfileLoader profiles;
    private final NotificationService notifications;
    private final NotificationRepository notificationRepository;
    private final Clock clock;

    public FavoriteService(FavoriteRepository favorites, InternshipOfferRepository offers, StudentProfileLoader profiles,
                           NotificationService notifications, NotificationRepository notificationRepository, Clock clock) {
        this.favorites = favorites;
        this.offers = offers;
        this.profiles = profiles;
        this.notifications = notifications;
        this.notificationRepository = notificationRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<FavoriteDto> list(Long userId) {
        LocalDate today = LocalDate.now(clock);
        return favorites.findByStudentIdOrderByCreatedAtDesc(profiles.basic(userId).getId()).stream()
                .map(f -> new FavoriteDto(f.getId(), OfferCard.from(f.getOffer()), f.getOffer().isOpenForApplications(today),
                        ChronoUnit.DAYS.between(today, f.getOffer().getDeadline()), f.getCreatedAt())).toList();
    }

    @Transactional(readOnly = true)
    public List<Long> ids(Long userId) {
        return favorites.findOfferIds(profiles.basic(userId).getId());
    }

    /** Idempotent: saving twice is not an error (PUT semantics). */
    @Transactional
    public void add(Long userId, Long offerId) {
        StudentProfile p = profiles.basic(userId);
        if (favorites.existsByStudentIdAndOfferId(p.getId(), offerId)) return;
        // v1.1 fix (IDOR): a student could bookmark a competitor's DRAFT offer by id and read its title in the list.
        InternshipOffer o = offers.findById(offerId).filter(InternshipOffer::isPubliclyVisible)
                .orElseThrow(() -> new NotFoundException("Offer not found."));
        favorites.save(new Favorite(p, o));
    }

    @Transactional
    public void remove(Long userId, Long offerId) {
        favorites.findByStudentIdAndOfferId(profiles.basic(userId).getId(), offerId).ifPresent(favorites::delete);
    }

    /** Daily: warn students when a saved offer closes within 3 days (once per offer). */
    @Scheduled(initialDelayString = "PT45S", fixedDelayString = "PT6H")
    @Transactional
    public void remindExpiringFavorites() {
        LocalDate today = LocalDate.now(clock);
        for (Favorite f : favorites.findExpiringBetween(today, today.plusDays(3))) {
            String link = "/internships/" + f.getOffer().getId();
            var user = f.getStudent().getUser();
            if (!notificationRepository.existsByRecipientIdAndTypeAndLink(user.getId(), NotificationType.FAVORITE_EXPIRING, link)) {
                notifications.notify(user, NotificationType.FAVORITE_EXPIRING, "Saved offer closing soon",
                        f.getOffer().getTitle() + " closes on " + f.getOffer().getDeadline() + ".", link);
            }
        }
    }
}
