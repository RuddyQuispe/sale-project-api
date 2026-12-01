package edu.bo.uyunidev.sale.project.modulith.auth.exception;

public class InvalidMfaCodeException extends AuthException {

    public InvalidMfaCodeException() {
        super(AuthErrorCode.AUTH_INVALID_MFA_CODE);
    }
}
