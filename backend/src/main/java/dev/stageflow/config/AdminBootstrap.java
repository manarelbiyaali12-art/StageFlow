package dev.stageflow.config;

import dev.stageflow.user.Role;
import dev.stageflow.user.User;
import dev.stageflow.user.UserRepository;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** One-time first administrator creation, only from the trusted production or private-local operator's environment. */
@Component
@Profile({"prod", "local-private"})
@Order(100)
@ConditionalOnProperty(name="ADMIN_BOOTSTRAP_ENABLED", havingValue="true")
public class AdminBootstrap implements ApplicationRunner {
    private final UserRepository users;
    private final String email;
    private final String hash;
    private final String fullName;
    private final boolean demoEnabled;
    public AdminBootstrap(UserRepository users, @Value("${ADMIN_BOOTSTRAP_EMAIL:}") String email,
                          @Value("${ADMIN_BOOTSTRAP_BCRYPT:}") String hash,
                          @Value("${ADMIN_BOOTSTRAP_NAME:StageFlow Administrator}") String fullName,
                          @Value("${stageflow.demo.enabled:false}") boolean demoEnabled) {
        this.users = users;
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.hash = hash;
        this.fullName = fullName.trim();
        this.demoEnabled = demoEnabled;
    }
    @Override @Transactional
    public void run(ApplicationArguments args) {
        if (demoEnabled) throw new IllegalStateException("Administrator bootstrap refuses demo mode");
        if (users.countByRole(Role.ADMIN) != 0) return;
        if (fullName.length() < 2 || fullName.length() > 120) throw new IllegalStateException("Invalid administrator name");
        if (email.length() > 190 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw new IllegalStateException("Set a valid ADMIN_BOOTSTRAP_EMAIL");
        if (!hash.matches("\\$2[aby]\\$12\\$[./A-Za-z0-9]{53}")) throw new IllegalStateException("Set ADMIN_BOOTSTRAP_BCRYPT to an offline BCrypt cost-12 hash");
        if (users.existsByEmailIgnoreCase(email)) throw new IllegalStateException("Bootstrap refuses to promote an existing account");
        User admin = new User(email, hash, fullName, Role.ADMIN);
        admin.markEmailVerified(); // trusted operator has to control this mailbox
        users.save(admin);
    }
}
