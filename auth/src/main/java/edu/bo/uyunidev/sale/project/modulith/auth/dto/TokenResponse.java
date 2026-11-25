package edu.bo.uyunidev.sale.project.modulith.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Successful token response (RFC 6749 section 5.1). {@code user} is an additional parameter, allowed by
 * the RFC, so the SPA can restore its session with a single call. The refresh token travels in a cookie.
 */
public record TokenResponse(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("token_type") String tokenType,
        @JsonProperty("expires_in") long expiresIn,
        UserDto user) {

    public static TokenResponse bearer(String accessToken, long expiresInSeconds, UserDto user) {
        return new TokenResponse(accessToken, "Bearer", expiresInSeconds, user);
    }
}
