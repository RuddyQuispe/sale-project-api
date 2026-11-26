package edu.bo.uyunidev.sale.project.modulith.auth.controller;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import edu.bo.uyunidev.sale.project.modulith.auth.dto.AuthTokens;
import edu.bo.uyunidev.sale.project.modulith.auth.dto.ForgotPasswordRequest;
import edu.bo.uyunidev.sale.project.modulith.auth.dto.LoginRequest;
import edu.bo.uyunidev.sale.project.modulith.auth.dto.TokenResponse;
import edu.bo.uyunidev.sale.project.modulith.auth.mapper.AuthMapper;
import edu.bo.uyunidev.sale.project.modulith.auth.spec.AuthService;
import edu.bo.uyunidev.sale.project.modulith.auth.spec.PasswordRecoveryService;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
class AuthController {

    private static final String REFRESH_COOKIE = "refresh_token";
    /** Sent only to auth endpoints (refresh, logout), never to the rest of the API. */
    private static final String REFRESH_COOKIE_PATH = "/api/auth";

    private final AuthService authService;
    private final PasswordRecoveryService passwordRecoveryService;
    private final AuthMapper mapper;

    @PostMapping("/login")
    ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return tokenResponse(authService.login(request.username(), request.password()));
    }

    @PostMapping("/refresh")
    ResponseEntity<TokenResponse> refresh(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        return tokenResponse(authService.refresh(refreshToken));
    }

    /** Always 202, whether or not the email is registered, so accounts cannot be enumerated. */
    @PostMapping("/forgot-password")
    ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordRecoveryService.requestPasswordReset(request.email());
        return ResponseEntity.accepted().build();
    }

    /** RFC 6749 section 5.1: token responses must not be cached. */
    private ResponseEntity<TokenResponse> tokenResponse(AuthTokens tokens) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .header(HttpHeaders.SET_COOKIE, refreshCookie(tokens).toString())
                .body(mapper.toTokenResponse(tokens));
    }

    /** RFC 6265: HttpOnly keeps the token away from JavaScript (XSS); SameSite=Strict blocks CSRF. */
    private ResponseCookie refreshCookie(AuthTokens tokens) {
        return ResponseCookie.from(REFRESH_COOKIE, tokens.refreshToken())
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(REFRESH_COOKIE_PATH)
                .maxAge(tokens.refreshTokenTtl())
                .build();
    }
}
