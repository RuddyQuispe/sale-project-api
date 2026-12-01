package edu.bo.uyunidev.sale.project.modulith.auth.spec;

/** Second factor with an authenticator app (Google Authenticator, Microsoft Authenticator, Authy...). */
public interface AuthenticatorAppService {

    /**
     * Generates a new secret for the user, replacing a pending one, and returns the otpauth URI that the client
     * renders as a QR code.
     *
     * @throws IllegalStateException if the user already confirmed an authenticator app
     */
    String startEnrollment(Long userId);

    /** Checks the code the user typed. An accepted code is consumed and cannot be used again. */
    boolean verify(Long userId, String code);
}
