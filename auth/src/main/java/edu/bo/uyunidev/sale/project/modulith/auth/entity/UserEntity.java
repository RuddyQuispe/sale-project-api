package edu.bo.uyunidev.sale.project.modulith.auth.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    /** Null until the user defines a password through the reset/invite flow. */
    @Column(name = "password_hash")
    private String passwordHash;

    @Column(nullable = false)
    private Boolean enabled = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** SHA-256 (hex) of the latest emailed reset token; null when none was requested. Valid only until resetTokenExpiresAt. */
    @Column(name = "reset_token_hash", unique = true, length = 64)
    private String resetTokenHash;

    @Column(name = "reset_token_expires_at")
    private LocalDateTime resetTokenExpiresAt;

    /** Wrong authenticator codes counting toward the next lock; a new link keeps it, a success or the lock clears it. */
    @Column(name = "reset_failed_attempts", nullable = false)
    private Integer resetFailedAttempts = 0;

    /** Password resets by authenticator code are refused until this instant. */
    @Column(name = "mfa_locked_until")
    private LocalDateTime mfaLockedUntil;

    /** Authenticator-app secret, encrypted; null until the user starts the enrollment. */
    @Column(name = "totp_secret_ciphertext")
    private String totpSecretCiphertext;

    /** Null while the enrollment is pending: the QR code was shown but no valid code was typed yet. */
    @Column(name = "totp_confirmed_at")
    private LocalDateTime totpConfirmedAt;

    /** Step of the last accepted code, so the same code cannot be used twice. */
    @Column(name = "totp_last_used_step")
    private Long totpLastUsedStep;
}
