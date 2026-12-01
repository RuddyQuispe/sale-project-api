package edu.bo.uyunidev.sale.project.modulith.auth.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import edu.bo.uyunidev.sale.project.modulith.auth.config.AuthProperties;
import edu.bo.uyunidev.sale.project.modulith.auth.dto.VerifyResetTokenResponse;
import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;
import edu.bo.uyunidev.sale.project.modulith.auth.exception.InvalidMfaCodeException;
import edu.bo.uyunidev.sale.project.modulith.auth.exception.InvalidResetTokenException;
import edu.bo.uyunidev.sale.project.modulith.auth.exception.MfaLockedException;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.RefreshTokenRepository;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.UserRepository;
import edu.bo.uyunidev.sale.project.modulith.auth.spec.AuthenticatorAppService;
import edu.bo.uyunidev.sale.project.modulith.auth.spec.PasswordRecoveryService;
import edu.bo.uyunidev.sale.project.modulith.notification.spec.NotificationService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class PasswordRecoveryServiceImpl implements PasswordRecoveryService {

    /** Wrong codes per account before the lock, so a reader of the mailbox cannot brute-force the 6 digits. */
    private static final int MAX_MFA_ATTEMPTS = 5;
    private static final Duration MFA_LOCK_DURATION = Duration.ofMinutes(15);

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final AuthenticatorAppService authenticatorApp;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;
    private final AuthProperties properties;

    @Override
    @Transactional
    public void requestPasswordReset(String email) {
        UserEntity user = this.users.findLockedByEmail(email.toLowerCase(Locale.ROOT))
                .filter(candidate -> Boolean.TRUE.equals(candidate.getEnabled()))
                .orElse(null);
        if (user == null) {
            return;
        }
        // Overwriting the hash invalidates the previous link: only the latest one works
        String token = OpaqueTokens.generate();
        user.setResetTokenHash(OpaqueTokens.hash(token));
        user.setResetTokenExpiresAt(LocalDateTime.now().plus(this.properties.passwordResetTokenTtl()));
        // An unconfirmed secret dies with its link: whoever saw an older link must not learn the one finally scanned
        if (user.getTotpConfirmedAt() == null) {
            user.setTotpSecretCiphertext(null);
            user.setTotpLastUsedStep(null);
        }

        String body = """
                We received a request to reset your password.

                Open this link to define a new one: %s?token=%s

                The link expires in %d minutes and works only once. If you did not ask for it, ignore this email.
                """.formatted(this.properties.passwordResetUrl(), token, this.properties.passwordResetTokenTtl().toMinutes());
        // Sent only after commit: a link whose hash failed to be stored must never reach the inbox
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                PasswordRecoveryServiceImpl.this.notificationService.sendEmail(user.getEmail(), "Reset your password", body);
            }
        });
    }

    @Override
    @Transactional
    public VerifyResetTokenResponse verifyResetToken(String token) {
        UserEntity user = this.userWithValidResetLink(token);
        if (user.getTotpConfirmedAt() != null) {
            return new VerifyResetTokenResponse(true, null);
        }
        return new VerifyResetTokenResponse(false, this.authenticatorApp.startEnrollment(user.getId()));
    }

    @Override
    @Transactional(noRollbackFor = InvalidMfaCodeException.class)
    public List<String> resetPassword(String token, String newPassword, String totpCode, String recoveryCode) {
        UserEntity user = this.userWithValidResetLink(token);
        LocalDateTime now = LocalDateTime.now();
        if (user.getMfaLockedUntil() != null && now.isBefore(user.getMfaLockedUntil())) {
            throw new MfaLockedException();
        }
        boolean secondFactorValid = totpCode != null
                ? this.authenticatorApp.verify(user.getId(), totpCode)
                : this.authenticatorApp.useRecoveryCode(user.getId(), recoveryCode);
        if (!secondFactorValid) {
            // noRollbackFor keeps this count, and a new link does not reset it, so guesses add up per account
            user.setResetFailedAttempts(user.getResetFailedAttempts() + 1);
            if (user.getResetFailedAttempts() >= MAX_MFA_ATTEMPTS) {
                user.setMfaLockedUntil(now.plus(MFA_LOCK_DURATION));
                user.setResetFailedAttempts(0);
                user.setResetTokenHash(null);
                user.setResetTokenExpiresAt(null);
            }
            throw new InvalidMfaCodeException();
        }
        user.setPasswordHash(this.passwordEncoder.encode(newPassword));
        user.setResetTokenHash(null);
        user.setResetTokenExpiresAt(null);
        user.setResetFailedAttempts(0);
        user.setMfaLockedUntil(null);
        // Whoever knew the old password may hold a session: a reset ends all of them
        this.refreshTokens.revokeAllActiveOf(user.getId(), now);
        // The first reset confirms the scanned authenticator, and only then are recovery codes issued
        return user.getTotpConfirmedAt() == null ? this.authenticatorApp.confirm(user.getId()) : List.of();
    }

    /** Row-locked, so two simultaneous requests with one link run one after another. */
    private UserEntity userWithValidResetLink(String token) {
        LocalDateTime now = LocalDateTime.now();
        return this.users.findLockedByResetTokenHash(OpaqueTokens.hash(token))
                .filter(user -> Boolean.TRUE.equals(user.getEnabled()) && now.isBefore(user.getResetTokenExpiresAt()))
                .orElseThrow(InvalidResetTokenException::new);
    }
}
