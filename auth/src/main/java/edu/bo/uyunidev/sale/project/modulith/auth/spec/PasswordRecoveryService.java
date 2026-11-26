package edu.bo.uyunidev.sale.project.modulith.auth.spec;

public interface PasswordRecoveryService {

    /**
     * Emails a single-use link to define a new password, replacing any previous unused link. Unknown or
     * disabled accounts are silently ignored, so the caller cannot learn which emails are registered.
     */
    void requestPasswordReset(String email);
}
