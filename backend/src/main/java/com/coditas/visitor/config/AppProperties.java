package com.coditas.visitor.config;

import java.time.ZoneId;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Strongly-typed view of the {@code app.*} settings in application.properties. */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String timezone,
        String frontendUrl,
        Jwt jwt,
        Cors cors,
        Storage storage,
        Overdue overdue,
        Mail mail,
        Seed seed) {

    public record Jwt(String secret, long expiryMinutes) {}

    public record Cors(List<String> allowedOrigins) {}

    public record Storage(String photoDir) {}

    public record Overdue(long checkIntervalMs, long reminderIntervalMinutes) {}

    public record Mail(boolean enabled, String from) {}

    public record Seed(boolean enabled, String defaultPassword) {}

    public ZoneId zoneId() {
        return ZoneId.of(timezone == null ? "Asia/Kolkata" : timezone);
    }
}
