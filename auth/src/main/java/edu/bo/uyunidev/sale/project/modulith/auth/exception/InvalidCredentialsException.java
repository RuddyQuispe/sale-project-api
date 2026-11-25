package edu.bo.uyunidev.sale.project.modulith.auth.exception;

/** Same error for unknown user, wrong password or disabled account, so accounts cannot be enumerated. */
public class InvalidCredentialsException extends AuthException {

    public InvalidCredentialsException() {
        super(AuthErrorCode.AUTH_INVALID_CREDENTIALS);
    }
}
