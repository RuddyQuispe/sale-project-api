package edu.bo.uyunidev.sale.project.modulith.security;

import java.time.Duration;
import java.time.Instant;

/**
 * A signed access token ready to be returned to a client.
 *
 * @param value     the compact JWT
 * @param expiresAt instant the token stops being valid
 * @param expiresIn lifetime of the token (RFC 6749 {@code expires_in})
 */
public record AccessToken(String value, Instant expiresAt, Duration expiresIn) {
}
