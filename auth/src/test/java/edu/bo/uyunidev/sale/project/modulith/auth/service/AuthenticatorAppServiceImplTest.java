package edu.bo.uyunidev.sale.project.modulith.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HexFormat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.encrypt.BytesEncryptor;

import edu.bo.uyunidev.sale.project.modulith.auth.PostgresTestcontainer;
import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.UserRepository;
import edu.bo.uyunidev.sale.project.modulith.auth.spec.AuthenticatorAppService;
import edu.bo.uyunidev.sale.project.modulith.security.TotpService;

/** The TOTP algorithm is covered by TotpServiceTest; this checks what auth stores on the user row. */
@SpringBootTest
@Import(PostgresTestcontainer.class)
class AuthenticatorAppServiceImplTest {

    @Autowired
    private AuthenticatorAppService authenticatorApp;
    @Autowired
    private TotpService totpService;
    @Autowired
    private UserRepository users;
    @Autowired
    private BytesEncryptor mfaSecretEncryptor;
    @Autowired
    private JdbcTemplate jdbc;

    private Long sellerId;

    @BeforeEach
    void createUser() {
        jdbc.update("DELETE FROM users WHERE username <> 'admin'");
        UserEntity user = new UserEntity();
        user.setUsername("seller");
        user.setEmail("seller@example.com");
        user.setCreatedAt(LocalDateTime.now());
        sellerId = users.save(user).getId();
    }

    @Test
    void enrollmentStoresTheSecretEncryptedAndReturnsItsOtpauthUri() {
        String uri = authenticatorApp.startEnrollment(sellerId);

        UserEntity stored = seller();
        assertThat(stored.getTotpConfirmedAt()).isNull();
        byte[] secret = secretOf(stored);
        assertThat(stored.getTotpSecretCiphertext()).doesNotContain(HexFormat.of().formatHex(secret));
        assertThat(uri).isEqualTo(totpService.otpauthUri("Sale Project", "seller", secret));
    }

    @Test
    void repeatedEnrollmentKeepsThePendingSecretSoAnAlreadyScannedQrStillWorks() {
        String firstUri = authenticatorApp.startEnrollment(sellerId);
        byte[] first = secretOf(seller());

        assertThat(authenticatorApp.startEnrollment(sellerId)).isEqualTo(firstUri);
        assertThat(secretOf(seller())).isEqualTo(first);
    }

    @Test
    void confirmedAuthenticatorCannotBeReplaced() {
        UserEntity user = seller();
        user.setTotpConfirmedAt(LocalDateTime.now());
        users.save(user);

        assertThatIllegalStateException().isThrownBy(() -> authenticatorApp.startEnrollment(sellerId));
    }

    @Test
    void acceptedCodeIsStoredAsUsedSoItCannotBeUsedAgain() {
        authenticatorApp.startEnrollment(sellerId);
        String code = totpService.codeAt(secretOf(seller()), Instant.now());

        assertThat(authenticatorApp.verify(sellerId, code)).isTrue();
        assertThat(seller().getTotpLastUsedStep()).isNotNull();
        assertThat(authenticatorApp.verify(sellerId, code)).isFalse();
    }

    @Test
    void wrongCodeOrMissingEnrollmentIsRejectedAndStoresNothing() {
        assertThat(authenticatorApp.verify(sellerId, "123456")).isFalse();
        authenticatorApp.startEnrollment(sellerId);

        assertThat(authenticatorApp.verify(sellerId, "abcdef")).isFalse();
        assertThat(seller().getTotpLastUsedStep()).isNull();
    }

    private UserEntity seller() {
        return users.findById(sellerId).orElseThrow();
    }

    private byte[] secretOf(UserEntity user) {
        return mfaSecretEncryptor.decrypt(HexFormat.of().parseHex(user.getTotpSecretCiphertext()));
    }
}
