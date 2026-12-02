package edu.bo.uyunidev.sale.project.modulith.auth.config;

import java.time.Duration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.hibernate.validator.constraints.time.DurationMin;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Auth settings read from {@code app.auth.*}. Validated at startup, so a missing value stops the application
 * instead of failing on the first request.
 *
 * @param refreshTokenTtl       lifetime of a refresh token (and of its cookie)
 * @param passwordResetTokenTtl lifetime of the link emailed to reset a password
 * @param passwordResetUrl      page of the web client that receives the link; {@code ?token=...} is appended to it
 */
@Validated
@ConfigurationProperties("app.auth")
public record AuthProperties(
        @NotNull Duration refreshTokenTtl,
        // At least a minute: the email states the lifetime in whole minutes
        @NotNull @DurationMin(minutes = 1) Duration passwordResetTokenTtl,
        @NotBlank String passwordResetUrl) {
}
