package edu.bo.uyunidev.sale.project.modulith.auth.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Stable error codes the client (React) can rely on, independent of the human-readable message. */
@Getter
@RequiredArgsConstructor
public enum AuthErrorCode {

    AUTH_INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid username or password"),
    AUTH_INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "Invalid or expired refresh token"),
    AUTH_INVALID_RESET_TOKEN(HttpStatus.BAD_REQUEST, "Invalid or expired password reset link"),
    AUTH_INVALID_MFA_CODE(HttpStatus.UNAUTHORIZED, "Invalid authenticator code"),
    AUTH_MFA_LOCKED(HttpStatus.TOO_MANY_REQUESTS, "Too many wrong authenticator codes, try again later");

    private final HttpStatus status;
    private final String message;
}
