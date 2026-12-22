package dev.gdprexport.app;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;
import java.time.Duration;

@ConfigurationProperties("export")
public record ExportProperties(Path configFile, String apiKey, Path workDirectory, int maxAttempts,
                               Duration linkValidity, Duration retention, String expirySchedule, Azure azure) {

    public record Azure(String connectionString, String container) {
    }
}
