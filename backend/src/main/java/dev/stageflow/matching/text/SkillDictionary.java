package dev.stageflow.matching.text;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Loads the skill catalog + aliases from MySQL into an immutable {@link SkillIndex}, refreshed at most every 10 minutes
 * (admins rarely edit the catalog; a stale index for a few minutes is harmless). Per instance, no shared cache needed.
 */
@Component
public class SkillDictionary {

    private static final Duration TTL = Duration.ofMinutes(10);

    private final JdbcTemplate jdbc;
    private final Clock clock;
    private volatile SkillIndex index;
    private volatile Instant loadedAt = Instant.EPOCH;

    public SkillDictionary(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public SkillIndex index() {
        Instant now = clock.instant();
        if (index == null || loadedAt.plus(TTL).isBefore(now)) {
            synchronized (this) {
                if (index == null || loadedAt.plus(TTL).isBefore(now)) {
                    index = load();
                    loadedAt = now;
                }
            }
        }
        return index;
    }

    private SkillIndex load() {
        Map<Long, String> skills = new HashMap<>();
        jdbc.query("SELECT id, name FROM skills", rs -> { skills.put(rs.getLong(1), rs.getString(2)); });
        Map<String, Long> aliases = new HashMap<>();
        jdbc.query("SELECT alias, skill_id FROM skill_aliases", rs -> { aliases.put(rs.getString(1), rs.getLong(2)); });
        return SkillIndex.build(skills, aliases);
    }
}
