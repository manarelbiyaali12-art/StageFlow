package dev.stageflow.auth;

import dev.stageflow.security.TokenHashing;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import dev.stageflow.shared.exception.BadRequestException;
import dev.stageflow.user.User;
import dev.stageflow.user.UserRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserTokenService {

    /** Anti-spam: at most one e-mail per minute and 5 per hour, per user and purpose. */
    static final Duration MIN_INTERVAL = Duration.ofSeconds(60);
    static final int MAX_PER_HOUR = 5;

    private final UserTokenRepository repository;
    private final UserRepository users;
    private final Clock clock;

    public UserTokenService(UserTokenRepository repository, UserRepository users, Clock clock) {
        this.repository = repository;
        this.users = users;
        this.clock = clock;
    }

    /** Returns the raw token to put in the e-mail, or empty if the rate limit is reached. */
    @Transactional
    public Optional<String> issue(User user, TokenPurpose purpose) {
        Instant now = clock.instant();
        boolean tooSoon = repository.findFirstByUserIdAndPurposeOrderByCreatedAtDesc(user.getId(), purpose)
                .map(t -> t.getCreatedAt().isAfter(now.minus(MIN_INTERVAL))).orElse(false);
        if (tooSoon || repository.countByUserIdAndPurposeAndCreatedAtAfter(user.getId(), purpose, now.minus(Duration.ofHours(1))) >= MAX_PER_HOUR) {
            return Optional.empty();
        }
        repository.invalidateAll(user.getId(), purpose, now);
        String raw = TokenHashing.newToken();
        repository.save(new UserToken(user, purpose, TokenHashing.sha256(raw), now));
        return Optional.of(raw);
    }

    /** Validates and burns the token; returns its user. Same message for every failure (no oracle). */
    @Transactional
    public User consume(String raw, TokenPurpose purpose) {
        if (raw == null || raw.isBlank()) throw invalid();
        Instant now = clock.instant();
        UserToken token = repository.findByTokenHash(TokenHashing.sha256(raw)).orElseThrow(UserTokenService::invalid);
        if (token.getPurpose() != purpose || token.getUsedAt() != null || !token.getExpiresAt().isAfter(now)) {
            throw invalid();
        }
        Long userId = token.getUser().getId();
        if (repository.markUsed(token.getId(), now) != 1) throw invalid();
        // markUsed() clears the persistence context (clearAutomatically): the User loaded above is now DETACHED and
        // changes to it would be silently lost. Reload a MANAGED instance. (Bug found by AuthFlowIntegrationTest.)
        return users.findById(userId).orElseThrow(UserTokenService::invalid);
    }

    @Scheduled(initialDelayString = "PT3M", fixedDelayString = "PT6H")
    @Transactional
    public void purge() {
        repository.purgeExpired(clock.instant().minus(Duration.ofDays(7)));
    }

    private static BadRequestException invalid() {
        return new BadRequestException("invalid-or-expired-token", "This link is invalid or has expired. Please request a new one.");
    }
}
