package edu.bo.uyunidev.sale.project.modulith.auth.dto;

/**
 * @param authenticatorConfirmed true when the user only has to type the code of an authenticator app already set up
 * @param otpauthUri             QR code content for a first-time setup; null when the authenticator is confirmed
 */
public record VerifyResetTokenResponse(boolean authenticatorConfirmed, String otpauthUri) {
}
