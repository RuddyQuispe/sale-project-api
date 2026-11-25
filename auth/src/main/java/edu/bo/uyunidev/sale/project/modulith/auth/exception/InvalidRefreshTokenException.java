package edu.bo.uyunidev.sale.project.modulith.auth.exception;

public class InvalidRefreshTokenException extends AuthException {

    public InvalidRefreshTokenException() {
        super(AuthErrorCode.AUTH_INVALID_REFRESH_TOKEN);
    }
}
