package edu.bo.uyunidev.sale.project.modulith.auth.service;

import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import edu.bo.uyunidev.sale.project.modulith.auth.config.AuthProperties;
import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.UserRepository;
import edu.bo.uyunidev.sale.project.modulith.auth.spec.PasswordRecoveryService;
import edu.bo.uyunidev.sale.project.modulith.notification.spec.NotificationService;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
class PasswordRecoveryServiceImpl implements PasswordRecoveryService {

    private final UserRepository users;
    private final NotificationService notificationService;
    private final AuthProperties properties;

    @Override
    @Transactional
    public void requestPasswordReset(String email) {
        UserEntity user = this.users.findLockedByEmail(email.toLowerCase(Locale.ROOT))
                .filter(UserEntity::isEnabled)
                .orElse(null);
        if (user == null) {
            return;
        }
        // Overwriting the hash invalidates the previous link: only the latest one works
        String token = OpaqueTokens.generate();
        user.setResetTokenHash(OpaqueTokens.hash(token));
        user.setResetTokenExpiresAt(LocalDateTime.now().plus(this.properties.passwordResetTokenTtl()));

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
}
