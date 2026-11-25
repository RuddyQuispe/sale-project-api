package edu.bo.uyunidev.sale.project.modulith.auth.service;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class InvalidRefreshTokenException extends ErrorResponseException {

    public InvalidRefreshTokenException() {
        super(HttpStatus.UNAUTHORIZED,
                ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Invalid or expired refresh token"), null);
    }
}
