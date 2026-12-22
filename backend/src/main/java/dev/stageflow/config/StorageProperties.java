package dev.stageflow.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "stageflow.storage")
public record StorageProperties(String root) { }
