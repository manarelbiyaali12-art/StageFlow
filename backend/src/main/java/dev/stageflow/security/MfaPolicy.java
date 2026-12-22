package dev.stageflow.security;

import dev.stageflow.user.Role;
import dev.stageflow.user.User;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.HexFormat;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Operator-enrolled TOTP. Secrets live in a mounted, private file, not in the database or Git. */
@Component
public class MfaPolicy {
    private record Credential(byte[] key, String version) {}
    private final Map<String, Credential> credentials;
    private final boolean requireAdmin;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    public MfaPolicy(@Value("${stageflow.mfa.secrets-file:}") String file,
                     @Value("${stageflow.mfa.require-admin:false}") boolean requireAdmin,
                     JdbcTemplate jdbc, Clock clock) {
        this.requireAdmin = requireAdmin; this.jdbc = jdbc; this.clock = clock;
        Map<String, Credential> map = new HashMap<>();
        try {
            if (!file.isBlank()) {
                for (String line : Files.readAllLines(Path.of(file))) {
                    if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
                    String[] fields = line.strip().split("\\s+");
                    if (fields.length != 2 || !fields[0].contains("@")) throw new IllegalArgumentException();
                    byte[] key = Totp.decode(fields[1]);
                    String version = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key));
                    if (map.putIfAbsent(fields[0].toLowerCase(Locale.ROOT), new Credential(key, version)) != null) throw new IllegalArgumentException();
                }
            }
        } catch (Exception ex) { throw new IllegalStateException("Invalid or unreadable MFA secrets file (details suppressed)"); }
        credentials = Map.copyOf(map);
    }
    private Credential credential(User user) { return credentials.get(user.getEmail().toLowerCase(Locale.ROOT)); }
    public boolean required(User user) { return credential(user) != null || (requireAdmin && user.getRole() == Role.ADMIN); }
    public String version(User user) { Credential c = credential(user); return c == null ? null : c.version(); }
    /** Called after password verification, in the login transaction. Atomic across processes. */
    public boolean verify(User user, String code) {
        Credential c = credential(user);
        if (c == null) return false;
        long step = Totp.match(c.key(), code, clock.instant().getEpochSecond());
        return step >= 0 && jdbc.update("update users set mfa_last_step = ? where id = ? and mfa_last_step < ?", step, user.getId(), step) == 1;
    }
    public boolean permits(User user, String sessionVersion) {
        String expected = version(user);
        if (!required(user)) return sessionVersion == null;
        return expected != null && expected.equals(sessionVersion);
    }
}
