package edu.bo.uyunidev.sale.project.modulith.auth.controller;

import java.time.Duration;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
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
import edu.bo.uyunidev.sale.project.modulith.auth.dto.ResetPasswordRequest;
import edu.bo.uyunidev.sale.project.modulith.auth.dto.ResetPasswordResponse;
import edu.bo.uyunidev.sale.project.modulith.auth.dto.TokenResponse;
import edu.bo.uyunidev.sale.project.modulith.auth.dto.VerifyResetTokenRequest;
import edu.bo.uyunidev.sale.project.modulith.auth.dto.VerifyResetTokenResponse;
import edu.bo.uyunidev.sale.project.modulith.auth.mapper.AuthMapper;
import edu.bo.uyunidev.sale.project.modulith.auth.spec.AuthService;
import edu.bo.uyunidev.sale.project.modulith.auth.spec.PasswordRecoveryService;
import edu.bo.uyunidev.sale.project.modulith.security.SessionTracing;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
class AuthController {

    private static final String REFRESH_COOKIE = "refresh_token";

    private final AuthService authService;
    private final PasswordRecoveryService passwordRecoveryService;
    private final AuthMapper mapper;

    @PostMapping("/login")
    ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return this.tokenResponse(this.authService.login(request.username(), request.password()), httpRequest);
    }

    @PostMapping("/refresh")
    ResponseEntity<TokenResponse> refresh(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
                                          HttpServletRequest httpRequest) {
        return this.tokenResponse(this.authService.refresh(refreshToken), httpRequest);
    }

    /** Public: the access token may already be expired; the SameSite=Strict cookie keeps other sites from logging the user out. */
    @PostMapping("/logout")
    ResponseEntity<Void> logout(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
        this.authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, this.refreshCookie("", Duration.ZERO).toString())
                .build();
    }

    /**
     * Always 202, whether or not the email is registered, so accounts cannot be enumerated.
     */
    @PostMapping("/forgot-password")
    ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        this.passwordRecoveryService.requestPasswordReset(request.email());
        return ResponseEntity.accepted().build();
    }

    /** No-store: the response may carry the authenticator secret inside the otpauth URI. */
    @PostMapping("/verify-reset-token")
    ResponseEntity<VerifyResetTokenResponse> verifyResetToken(@Valid @RequestBody VerifyResetTokenRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(this.passwordRecoveryService.verifyResetToken(request.token()));
    }

    @PostMapping("/reset-password")
    ResponseEntity<ResetPasswordResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        List<String> recoveryCodes = this.passwordRecoveryService.resetPassword(
                request.token(), request.newPassword(), request.totpCode(), request.recoveryCode());
        if (recoveryCodes.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        // Shown once and usable instead of the authenticator code: no cache may keep them
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new ResetPasswordResponse(recoveryCodes));
    }

    /**
     * RFC 6749 section 5.1: token responses must not be cached.
     * RFC 6265: HttpOnly keeps the refresh token away from JavaScript (XSS), SameSite=Strict blocks CSRF,
     * and the path sends it only to auth endpoints, never to the rest of the API.
     * These requests carry no access token, so they tag their own trace with the session they open or keep.
     */
    private ResponseEntity<TokenResponse> tokenResponse(AuthTokens tokens, HttpServletRequest httpRequest) {
        SessionTracing.tag(httpRequest, tokens.user().id().toString(), tokens.sessionId());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .header(HttpHeaders.SET_COOKIE, this.refreshCookie(tokens.refreshToken(), tokens.refreshTokenTtl()).toString())
                .body(this.mapper.toTokenResponse(tokens));
    }

    /** Logout clears the cookie with the same attributes, otherwise the browser keeps the original one. */
    private ResponseCookie refreshCookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path("/api/auth")
                .maxAge(maxAge)
                .build();
    }
}
