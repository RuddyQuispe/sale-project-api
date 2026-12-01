package edu.bo.uyunidev.sale.project.modulith.auth.dto;

import java.util.List;

/** @param recoveryCodes single-use codes to type instead of the authenticator code; shown only this once */
public record ResetPasswordResponse(List<String> recoveryCodes) {
}
