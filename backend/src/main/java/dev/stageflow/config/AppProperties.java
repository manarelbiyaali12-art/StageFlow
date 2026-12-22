package dev.stageflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code stageflow.app.*}: public URL of the frontend (used to build links in e-mails)
 * and mail settings. Bound from application.yml / environment variables.
 */
@ConfigurationProperties(prefix = "stageflow.app")
public record AppProperties(String baseUrl, String mailFrom, boolean mailDispatchEnabled) {

    public AppProperties {
        if (baseUrl == null || baseUrl.isBlank()) baseUrl = "http://localhost:4200";
        if (baseUrl.endsWith("/")) baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        if (mailFrom == null || mailFrom.isBlank()) mailFrom = "StageFlow <no-reply@stageflow.local>";
    }

    public String link(String pathAndQuery) {
        return baseUrl + pathAndQuery;
    }
}
