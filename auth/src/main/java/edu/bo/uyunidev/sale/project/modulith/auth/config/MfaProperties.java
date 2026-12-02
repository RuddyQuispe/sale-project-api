package edu.bo.uyunidev.sale.project.modulith.auth.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Second factor settings read from {@code app.auth.mfa.*}.
 *
 * @param issuer             name the authenticator app shows next to the account
 * @param encryptionPassword password the AES-GCM key of the stored secrets is derived from
 * @param encryptionSalt     hex-encoded salt of that key derivation
 */
@Validated
@ConfigurationProperties("app.auth.mfa")
public record MfaProperties(
        @NotBlank String issuer,
        @NotBlank String encryptionPassword,
        @NotBlank @Pattern(regexp = "([0-9a-fA-F]{2})+", message = "must be hex-encoded") String encryptionSalt) {
}
