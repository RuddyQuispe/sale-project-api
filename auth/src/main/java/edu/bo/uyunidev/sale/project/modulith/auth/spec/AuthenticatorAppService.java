package edu.bo.uyunidev.sale.project.modulith.auth.spec;

/** Second factor with an authenticator app (Google Authenticator, Microsoft Authenticator, Authy...). */
public interface AuthenticatorAppService {

    /**
     * Returns the otpauth URI that the client renders as a QR code, generating the secret on the first call and
     * returning the same pending one afterwards.
     *
     * @throws IllegalStateException if the user already confirmed an authenticator app
     */
    String startEnrollment(Long userId);

    /** Checks the code the user typed. An accepted code is consumed and cannot be used again. */
    boolean verify(Long userId, String code);
}
