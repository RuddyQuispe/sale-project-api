package edu.bo.uyunidev.sale.project.modulith.auth.exception;

import lombok.Getter;

@Getter
public abstract class AuthException extends RuntimeException {

    private final AuthErrorCode errorCode;

    protected AuthException(AuthErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }
}
