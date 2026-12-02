package edu.bo.uyunidev.sale.project.modulith.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Attempts allowed per client address on each public auth endpoint, read from {@code app.security.rate-limit.*}.
 *
 * @param requests attempts allowed in one window
 * @param window   length of the window; the counter starts again when it ends
 */
@ConfigurationProperties("app.security.rate-limit")
public record RateLimitProperties(Integer requests, Duration window) {

    public RateLimitProperties {
        if (requests == null || requests < 1 || window == null || window.isNegative() || window.isZero()) {
            throw new IllegalArgumentException("app.security.rate-limit needs requests >= 1 and a positive window");
        }
    }
}
