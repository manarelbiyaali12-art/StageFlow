package dev.stageflow.security;

import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Binds the {@code stageflow.security.*} block of application.yml (type-safe configuration). */
@ConfigurationProperties(prefix = "stageflow.security")
public record SecurityProperties(String jwtSecret, Duration accessTokenTtl, Duration refreshTokenTtl,
                                 boolean cookieSecure, List<String> allowedOrigins, boolean swaggerPublic) {

    public SecurityProperties {
        if (jwtSecret == null || jwtSecret.length() < 32) {
            throw new IllegalStateException("stageflow.security.jwt-secret must be at least 32 characters (256 bits)");
        }
    }
}
