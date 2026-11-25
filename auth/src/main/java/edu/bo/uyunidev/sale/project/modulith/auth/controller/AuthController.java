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

import edu.bo.uyunidev.sale.project.modulith.auth.dto.LoginRequest;
import edu.bo.uyunidev.sale.project.modulith.auth.dto.TokenResponse;
import edu.bo.uyunidev.sale.project.modulith.auth.service.AuthService;
import edu.bo.uyunidev.sale.project.modulith.auth.service.AuthTokens;

@RestController
@RequestMapping("/api/auth")
class AuthController {

    static final String REFRESH_COOKIE = "refresh_token";
    /** The cookie is only sent to auth endpoints (refresh, logout), never to the rest of the API. */
    private static final String REFRESH_COOKIE_PATH = "/api/auth";

    private final AuthService authService;

    AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return tokenResponse(authService.login(request.username(), request.password()));
    }

    @PostMapping("/refresh")
    ResponseEntity<TokenResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        return tokenResponse(authService.refresh(refreshToken));
    }

    private ResponseEntity<TokenResponse> tokenResponse(AuthTokens tokens) {
        // RFC 6265: HttpOnly keeps the token away from JavaScript (XSS); SameSite=Strict blocks CSRF
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE, tokens.refreshToken())
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(REFRESH_COOKIE_PATH)
                .maxAge(tokens.refreshTokenTtl())
                .build();

        TokenResponse body = TokenResponse.bearer(tokens.accessToken().value(),
                tokens.accessToken().expiresIn().toSeconds(), tokens.user());

        // RFC 6749 section 5.1: token responses must not be cached
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(body);
    }
}
