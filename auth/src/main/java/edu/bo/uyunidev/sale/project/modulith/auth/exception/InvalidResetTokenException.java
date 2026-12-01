package edu.bo.uyunidev.sale.project.modulith.auth.exception;

public class InvalidResetTokenException extends AuthException {

    public InvalidResetTokenException() {
        super(AuthErrorCode.AUTH_INVALID_RESET_TOKEN);
    }
}
