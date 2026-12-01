package edu.bo.uyunidev.sale.project.modulith.auth.dto;

import java.time.Duration;

import edu.bo.uyunidev.sale.project.modulith.security.AccessToken;

/** Result of a successful login or refresh. */
public record AuthTokens(AccessToken accessToken, String refreshToken, Duration refreshTokenTtl, UserDto user) {
}
