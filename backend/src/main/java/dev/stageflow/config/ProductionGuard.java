package dev.stageflow.config;

import dev.stageflow.security.SecurityProperties;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Fails fast if the production profile is started with development secrets or the demo seed. */
@Component
@Profile("prod")
@org.springframework.core.annotation.Order(0)
public class ProductionGuard implements ApplicationRunner {

    private final SecurityProperties security;
    private final AppProperties app;
    private final boolean demo;
    private final boolean scanRequired;

    public ProductionGuard(SecurityProperties security, AppProperties app,
                           @org.springframework.beans.factory.annotation.Value("${stageflow.demo.enabled:false}") boolean demo,
                           @org.springframework.beans.factory.annotation.Value("${stageflow.storage.scan-required:false}") boolean scanRequired) {
        this.security = security;
        this.app = app;
        this.demo = demo;
        this.scanRequired = scanRequired;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (security.jwtSecret().startsWith("dev-only") || security.jwtSecret().startsWith("replace-with-") || security.jwtSecret().length() < 48) {
            throw new IllegalStateException("prod: JWT_SECRET must be a random value of at least 48 characters");
        }
        if (!security.cookieSecure()) throw new IllegalStateException("prod: cookies must be Secure (HTTPS)");
        if (!scanRequired) throw new IllegalStateException("prod: CV antivirus scanning is mandatory");
        if (security.swaggerPublic()) throw new IllegalStateException("prod: public Swagger is forbidden");
        if (demo) throw new IllegalStateException("prod: DEMO_MODE must be false");
        // Links in e-mails (verify, reset, invitation) are built from APP_BASE_URL: a localhost/http value would send broken links.
        try {
            dev.stageflow.seo.SitemapXml.origin(app.baseUrl());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("prod: APP_BASE_URL must be the public https:// origin of the application");
        }
    }
}
