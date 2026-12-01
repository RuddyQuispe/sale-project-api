package edu.bo.uyunidev.sale.project.modulith.auth.dto;

import java.nio.charset.StandardCharsets;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The second factor is either the authenticator code or, when the app is lost, one of the recovery codes. */
public record ResetPasswordRequest(
        @NotBlank @Size(max = 64) String token,
        @NotBlank @Size(min = 12) String newPassword,
        @Pattern(regexp = "\\d{6}") String totpCode,
        // Dashes are optional and case is ignored: the code may be typed from a printout
        @Pattern(regexp = "[0-9a-fA-F]{5}(-?[0-9a-fA-F]{5}){3}") String recoveryCode) {

    /** The only upper limit: bcrypt rejects passwords past 72 bytes, and an accented character takes two of them in UTF-8. */
    @AssertTrue(message = "must be at most 72 bytes in UTF-8")
    boolean isNewPasswordWithinBcryptLimit() {
        return this.newPassword == null || this.newPassword.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    @AssertTrue(message = "exactly one of totpCode or recoveryCode is required")
    boolean isExactlyOneSecondFactor() {
        return (this.totpCode == null) != (this.recoveryCode == null);
    }
}
