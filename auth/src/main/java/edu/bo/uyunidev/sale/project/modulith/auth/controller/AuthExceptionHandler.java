package edu.bo.uyunidev.sale.project.modulith.auth.controller;

import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import edu.bo.uyunidev.sale.project.modulith.auth.exception.AuthErrorCode;
import edu.bo.uyunidev.sale.project.modulith.auth.exception.AuthException;

/** Renders auth errors as RFC 9457 problem details, adding the {@code code} extension member. */
@RestControllerAdvice(assignableTypes = AuthController.class)
class AuthExceptionHandler {

    private static final String CODE_PROPERTY = "code";

    @ExceptionHandler(AuthException.class)
    ProblemDetail handle(AuthException exception) {
        AuthErrorCode errorCode = exception.getErrorCode();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(errorCode.getStatus(), errorCode.getMessage());
        problem.setProperty(CODE_PROPERTY, errorCode.name());
        return problem;
    }
}
