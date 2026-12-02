package edu.bo.uyunidev.sale.project.modulith.auth.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;

import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import edu.bo.uyunidev.sale.project.modulith.auth.config.MfaProperties;
import edu.bo.uyunidev.sale.project.modulith.auth.entity.RecoveryCodeEntity;
import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.RecoveryCodeRepository;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.UserRepository;
import edu.bo.uyunidev.sale.project.modulith.auth.spec.AuthenticatorAppService;
import edu.bo.uyunidev.sale.project.modulith.security.TotpService;
import lombok.RequiredArgsConstructor;

/** Keeps the user's authenticator-app secret encrypted on the user row; the TOTP algorithm lives in {@link TotpService}. */
@Service
@RequiredArgsConstructor
class AuthenticatorAppServiceImpl implements AuthenticatorAppService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final RecoveryCodeRepository recoveryCodes;
    private final BytesEncryptor mfaSecretEncryptor;
    private final TotpService totpService;
    private final MfaProperties properties;

    @Override
    @Transactional
    public String startEnrollment(Long userId) {
        UserEntity user = this.users.findLockedById(userId).orElseThrow();
        // Replacing a confirmed secret would let whoever holds a session rebind the second factor
        if (user.getTotpConfirmedAt() != null) {
            throw new IllegalStateException("User " + user.getId() + " already confirmed an authenticator app");
        }
        // A pending secret is reused: a reload or a retried request must not invalidate a QR code already scanned
        if (user.getTotpSecretCiphertext() != null) {
            byte[] pending = this.mfaSecretEncryptor.decrypt(HexFormat.of().parseHex(user.getTotpSecretCiphertext()));
            return this.totpService.otpauthUri(this.properties.issuer(), user.getUsername(), pending);
        }
        byte[] secret = this.totpService.newSecret();
        user.setTotpSecretCiphertext(HexFormat.of().formatHex(this.mfaSecretEncryptor.encrypt(secret)));
        user.setTotpLastUsedStep(null);
        return this.totpService.otpauthUri(this.properties.issuer(), user.getUsername(), secret);
    }

    @Override
    @Transactional
    public boolean verify(Long userId, String code) {
        // Row lock: two simultaneous requests with the same code are serialized, so only one consumes it
        UserEntity user = this.users.findLockedById(userId).orElseThrow();
        if (user.getTotpSecretCiphertext() == null) {
            return false;
        }
        byte[] secret = this.mfaSecretEncryptor.decrypt(HexFormat.of().parseHex(user.getTotpSecretCiphertext()));
        OptionalLong acceptedStep = this.totpService.verify(secret, code, user.getTotpLastUsedStep(), Instant.now());
        if (acceptedStep.isEmpty()) {
            return false;
        }
        user.setTotpLastUsedStep(acceptedStep.getAsLong());
        return true;
    }

    @Override
    @Transactional
    public List<String> confirm(Long userId) {
        UserEntity user = this.users.findLockedById(userId).orElseThrow();
        if (user.getTotpSecretCiphertext() == null || user.getTotpConfirmedAt() != null) {
            throw new IllegalStateException("User " + user.getId() + " has no pending authenticator app to confirm");
        }
        LocalDateTime now = LocalDateTime.now();
        user.setTotpConfirmedAt(now);

        List<String> codes = new ArrayList<>();
        List<RecoveryCodeEntity> entities = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            // 80 bits each: too many to guess, so an unsalted SHA-256 is enough to store them
            byte[] bytes = new byte[10];
            RANDOM.nextBytes(bytes);
            String hex = HexFormat.of().formatHex(bytes);
            codes.add(String.join("-", hex.substring(0, 5), hex.substring(5, 10), hex.substring(10, 15), hex.substring(15)));
            RecoveryCodeEntity entity = new RecoveryCodeEntity();
            entity.setUser(user);
            entity.setCodeHash(OpaqueTokens.hash(hex));
            entity.setCreatedAt(now);
            entities.add(entity);
        }
        this.recoveryCodes.saveAll(entities);
        return codes;
    }

    @Override
    @Transactional
    public boolean useRecoveryCode(Long userId, String code) {
        String normalized = code.replace("-", "").toLowerCase(Locale.ROOT);
        return this.recoveryCodes.findLockedByUserIdAndCodeHashAndUsedAtIsNull(userId, OpaqueTokens.hash(normalized))
                .map(recoveryCode -> {
                    recoveryCode.setUsedAt(LocalDateTime.now());
                    return true;
                })
                .orElse(false);
    }
}
