package edu.bo.uyunidev.sale.project.modulith.auth.exception;

public class MfaLockedException extends AuthException {

    public MfaLockedException() {
        super(AuthErrorCode.AUTH_MFA_LOCKED);
    }
}
