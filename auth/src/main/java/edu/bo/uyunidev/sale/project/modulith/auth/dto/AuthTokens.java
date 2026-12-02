package edu.bo.uyunidev.sale.project.modulith.auth.dto;

import java.time.Duration;

import edu.bo.uyunidev.sale.project.modulith.security.AccessToken;

/**
 * Result of a successful login or refresh.
 *
 * @param sessionId id of the login session, the {@code sid} claim of the access token
 */
public record AuthTokens(AccessToken accessToken, String refreshToken, Duration refreshTokenTtl, UserDto user,
                         String sessionId) {
}
