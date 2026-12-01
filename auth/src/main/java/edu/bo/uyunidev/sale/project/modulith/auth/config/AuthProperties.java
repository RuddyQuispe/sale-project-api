package edu.bo.uyunidev.sale.project.modulith.auth.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Auth settings read from {@code app.auth.*}.
 *
 * @param refreshTokenTtl lifetime of a refresh token (and of its cookie)
 */
@ConfigurationProperties("app.auth")
public record AuthProperties(Duration refreshTokenTtl) {
}
