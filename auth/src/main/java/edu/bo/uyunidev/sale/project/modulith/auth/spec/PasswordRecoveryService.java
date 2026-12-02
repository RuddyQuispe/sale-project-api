package edu.bo.uyunidev.sale.project.modulith.auth.spec;

import java.util.List;

import edu.bo.uyunidev.sale.project.modulith.auth.dto.VerifyResetTokenResponse;
import edu.bo.uyunidev.sale.project.modulith.auth.exception.InvalidMfaCodeException;
import edu.bo.uyunidev.sale.project.modulith.auth.exception.InvalidResetTokenException;
import edu.bo.uyunidev.sale.project.modulith.auth.exception.MfaLockedException;

public interface PasswordRecoveryService {

    /**
     * Emails a single-use link to define a new password, replacing any previous unused link. Unknown or
     * disabled accounts are silently ignored, so the caller cannot learn which emails are registered.
     */
    void requestPasswordReset(String email);

    /**
     * Checks the emailed link. A user without a confirmed authenticator app gets a pending secret (the same one on every call) and the URI
     * to render as a QR code; otherwise only the code of the app already set up is needed.
     *
     * @throws InvalidResetTokenException if the link is unknown, expired, already used or of a disabled user
     */
    VerifyResetTokenResponse verifyResetToken(String token);

    /**
     * Sets the new password when the link and the authenticator code (or a recovery code) are valid, confirms a pending
     * authenticator and ends every open session. The link works once; five wrong codes, counted per account across links,
     * invalidate it and lock resets for fifteen minutes.
     *
     * @param totpCode     the authenticator code, or null when a recovery code is given
     * @param recoveryCode a recovery code, or null when the authenticator code is given
     * @return the recovery codes issued when this reset confirms the authenticator; empty otherwise
     * @throws InvalidResetTokenException if the link is not valid
     * @throws InvalidMfaCodeException    if the authenticator or recovery code is wrong
     * @throws MfaLockedException          while the account is locked after too many wrong codes
     */
    List<String> resetPassword(String token, String newPassword, String totpCode, String recoveryCode);
}
