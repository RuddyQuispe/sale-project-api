package edu.bo.uyunidev.sale.project.modulith.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.UserRepository;
import edu.bo.uyunidev.sale.project.modulith.notification.spec.NotificationService;
import edu.bo.uyunidev.sale.project.modulith.security.TotpService;

// Request authorization is not configured yet, so Boot's default security filter is bypassed here.
@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@Import(PostgresTestcontainer.class)
class PasswordResetTest {

    private static final String TOKEN = "emailed-reset-token";
    private static final String NEW_PASSWORD = "a-brand-new-passphrase";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private TotpService totpService;
    @Autowired
    private BytesEncryptor mfaSecretEncryptor;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoBean
    private NotificationService notificationService;

    private Long sellerId;

    @BeforeEach
    void createUserWithResetLink() {
        jdbc.update("DELETE FROM refresh_tokens");
        jdbc.update("DELETE FROM recovery_codes");
        jdbc.update("DELETE FROM users WHERE username <> 'admin'");
        UserEntity user = new UserEntity();
        user.setUsername("seller");
        user.setEmail("seller@example.com");
        user.setPasswordHash(passwordEncoder.encode("the-old-passphrase"));
        user.setCreatedAt(LocalDateTime.now());
        user.setResetTokenHash(sha256(TOKEN));
        user.setResetTokenExpiresAt(LocalDateTime.now().plusMinutes(30));
        sellerId = users.save(user).getId();
    }

    @Test
    void verifyingTheLinkOfAUserWithoutAuthenticatorReturnsTheQrUriOfANewPendingSecret() throws Exception {
        mvc.perform(verifyResetToken(TOKEN))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.authenticatorConfirmed").value(false))
                .andExpect(jsonPath("$.otpauthUri").value(org.hamcrest.Matchers.startsWith("otpauth://totp/")));

        UserEntity user = seller();
        assertThat(user.getTotpSecretCiphertext()).isNotNull();
        assertThat(user.getTotpConfirmedAt()).isNull();
    }

    @Test
    void verifyingTheLinkAgainReturnsTheSameQrUri() throws Exception {
        String first = mvc.perform(verifyResetToken(TOKEN)).andReturn().getResponse().getContentAsString();

        mvc.perform(verifyResetToken(TOKEN)).andExpect(content().json(first));
    }

    @Test
    void verifyingTheLinkOfAUserWithConfirmedAuthenticatorOnlyAsksForTheCode() throws Exception {
        mvc.perform(verifyResetToken(TOKEN)).andExpect(status().isOk());
        jdbc.update("UPDATE users SET totp_confirmed_at = now() WHERE id = ?", sellerId);
        String secretBefore = seller().getTotpSecretCiphertext();

        mvc.perform(verifyResetToken(TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticatorConfirmed").value(true))
                .andExpect(jsonPath("$.otpauthUri").doesNotExist());

        assertThat(seller().getTotpSecretCiphertext()).isEqualTo(secretBefore);
    }

    @Test
    void unknownExpiredOrDisabledLinksAreRejected() throws Exception {
        mvc.perform(verifyResetToken("not-the-emailed-token")).andExpect(invalidResetToken());

        jdbc.update("UPDATE users SET reset_token_expires_at = now() - interval '1 minute' WHERE id = ?", sellerId);
        mvc.perform(verifyResetToken(TOKEN)).andExpect(invalidResetToken());
        mvc.perform(resetPassword(TOKEN, NEW_PASSWORD, "123456")).andExpect(invalidResetToken());

        jdbc.update("UPDATE users SET reset_token_expires_at = now() + interval '30 minutes', enabled = false WHERE id = ?", sellerId);
        mvc.perform(verifyResetToken(TOKEN)).andExpect(invalidResetToken());
    }

    @Test
    void validCodeSetsThePasswordConfirmsTheAuthenticatorReturnsTenRecoveryCodesOnceAndEndsEverySession() throws Exception {
        mvc.perform(verifyResetToken(TOKEN)).andExpect(status().isOk());
        jdbc.update("""
                INSERT INTO refresh_tokens (user_id, token_hash, expires_at, created_at)
                VALUES (?, ?, now() + interval '7 days', now())""", sellerId, sha256("open-session"));

        String body = mvc.perform(resetPassword(TOKEN, NEW_PASSWORD, this.currentCode()))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.recoveryCodes.length()").value(10))
                .andReturn().getResponse().getContentAsString();

        java.util.List<String> codes = com.jayway.jsonpath.JsonPath.read(body, "$.recoveryCodes");
        assertThat(codes).doesNotHaveDuplicates().allMatch(code -> code.matches("[0-9a-f]{5}(-[0-9a-f]{5}){3}"));
        // Only hashes are stored, so a leaked database exposes no usable code
        assertThat(jdbc.queryForList("SELECT code_hash FROM recovery_codes WHERE user_id = ? AND used_at IS NULL", String.class, sellerId))
                .containsExactlyInAnyOrderElementsOf(codes.stream().map(code -> sha256(code.replace("-", ""))).toList());
        UserEntity user = seller();
        assertThat(passwordEncoder.matches(NEW_PASSWORD, user.getPasswordHash())).isTrue();
        assertThat(user.getResetTokenHash()).isNull();
        assertThat(user.getTotpConfirmedAt()).isNotNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE revoked_at IS NULL", Integer.class)).isZero();
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"seller\",\"password\":\"%s\"}".formatted(NEW_PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void resetKeepsTheConfirmationOfAnAuthenticatorAlreadySetUp() throws Exception {
        mvc.perform(verifyResetToken(TOKEN)).andExpect(status().isOk());
        jdbc.update("UPDATE users SET totp_confirmed_at = TIMESTAMP '2026-01-01 10:00:00' WHERE id = ?", sellerId);

        mvc.perform(resetPassword(TOKEN, NEW_PASSWORD, this.currentCode())).andExpect(status().isNoContent());

        assertThat(seller().getTotpConfirmedAt()).isEqualTo(LocalDateTime.of(2026, 1, 1, 10, 0));
    }

    @Test
    void wrongCodesAddUpAcrossLinksAndFiveOfThemLockTheResetForFifteenMinutes() throws Exception {
        mvc.perform(verifyResetToken(TOKEN)).andExpect(status().isOk());
        for (int attempt = 1; attempt <= 4; attempt++) {
            mvc.perform(resetPassword(TOKEN, NEW_PASSWORD, this.wrongCode())).andExpect(status().isUnauthorized());
        }
        String secondLink = this.requestNewLink();
        mvc.perform(verifyResetToken(secondLink)).andExpect(status().isOk());
        mvc.perform(resetPassword(secondLink, NEW_PASSWORD, this.wrongCode())).andExpect(status().isUnauthorized());

        String thirdLink = this.requestNewLink();
        mvc.perform(verifyResetToken(thirdLink)).andExpect(status().isOk());
        mvc.perform(resetPassword(thirdLink, NEW_PASSWORD, this.currentCode()))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("AUTH_MFA_LOCKED"));
        assertThat(seller().getMfaLockedUntil())
                .isCloseTo(LocalDateTime.now().plusMinutes(15), org.assertj.core.api.Assertions.within(1, java.time.temporal.ChronoUnit.MINUTES));

        jdbc.update("UPDATE users SET mfa_locked_until = now() - interval '1 second' WHERE id = ?", sellerId);
        mvc.perform(resetPassword(thirdLink, NEW_PASSWORD, this.currentCode())).andExpect(status().isOk());
    }

    @Test
    void newLinkDiscardsThePendingSecretSoAnOldLinkCannotLeakTheFinalOne() throws Exception {
        String firstUri = this.otpauthUriOf(verifyResetToken(TOKEN));

        String secondLink = this.requestNewLink();
        String secondUri = this.otpauthUriOf(verifyResetToken(secondLink));

        assertThat(secondUri).startsWith("otpauth://totp/").isNotEqualTo(firstUri);
    }

    @Test
    void linkWorksOnlyOnce() throws Exception {
        mvc.perform(verifyResetToken(TOKEN)).andExpect(status().isOk());
        mvc.perform(resetPassword(TOKEN, NEW_PASSWORD, this.currentCode())).andExpect(status().isOk());

        mvc.perform(resetPassword(TOKEN, "yet-another-passphrase", this.currentCode())).andExpect(invalidResetToken());
    }

    @Test
    void wrongCodeKeepsThePasswordAndFifthWrongCodeInvalidatesTheLink() throws Exception {
        mvc.perform(verifyResetToken(TOKEN)).andExpect(status().isOk());
        String oldHash = seller().getPasswordHash();
        String wrongCode = this.currentCode().equals("000000") ? "111111" : "000000";

        for (int attempt = 1; attempt <= 5; attempt++) {
            mvc.perform(resetPassword(TOKEN, NEW_PASSWORD, wrongCode))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH_INVALID_MFA_CODE"));
        }

        assertThat(seller().getPasswordHash()).isEqualTo(oldHash);
        mvc.perform(resetPassword(TOKEN, NEW_PASSWORD, this.currentCode())).andExpect(invalidResetToken());
    }

    @Test
    void simultaneousResetsWithTheSameCodeSucceedOnlyOnce() throws Exception {
        mvc.perform(verifyResetToken(TOKEN)).andExpect(status().isOk());
        String code = this.currentCode();
        int requests = 4;
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> request = () -> {
            start.await();
            return mvc.perform(resetPassword(TOKEN, NEW_PASSWORD, code)).andReturn().getResponse().getStatus();
        };

        try (ExecutorService pool = Executors.newFixedThreadPool(requests)) {
            var responses = java.util.stream.IntStream.range(0, requests).mapToObj(i -> pool.submit(request)).toList();
            start.countDown();
            int succeeded = 0;
            for (Future<Integer> response : responses) {
                succeeded += response.get() == 200 ? 1 : 0;
            }
            assertThat(succeeded).isEqualTo(1);
        }
    }

    @Test
    void recoveryCodeReplacesTheAuthenticatorCodeOnceAndIssuesNoNewCodes() throws Exception {
        mvc.perform(verifyResetToken(TOKEN)).andExpect(status().isOk());
        String body = mvc.perform(resetPassword(TOKEN, NEW_PASSWORD, this.currentCode()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String recoveryCode = com.jayway.jsonpath.JsonPath.read(body, "$.recoveryCodes[0]");

        String secondLink = this.requestNewLink();
        // Typed in upper case and without dashes, as read from a printout
        mvc.perform(resetPasswordWithRecoveryCode(secondLink, "yet-another-passphrase", recoveryCode.replace("-", "").toUpperCase()))
                .andExpect(status().isNoContent());
        assertThat(passwordEncoder.matches("yet-another-passphrase", seller().getPasswordHash())).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM recovery_codes WHERE user_id = ? AND used_at IS NULL", Integer.class, sellerId)).isEqualTo(9);

        String thirdLink = this.requestNewLink();
        mvc.perform(resetPasswordWithRecoveryCode(thirdLink, NEW_PASSWORD, recoveryCode))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_INVALID_MFA_CODE"));
        assertThat(seller().getResetFailedAttempts()).isEqualTo(1);
    }

    @Test
    void recoveryCodeOfAnotherUserIsRejected() throws Exception {
        UserEntity other = new UserEntity();
        other.setUsername("buyer");
        other.setEmail("buyer@example.com");
        other.setCreatedAt(LocalDateTime.now());
        Long otherId = users.save(other).getId();
        jdbc.update("INSERT INTO recovery_codes (user_id, code_hash, created_at) VALUES (?, ?, now())",
                otherId, sha256("0123a4567b89abcdef01"));

        mvc.perform(resetPasswordWithRecoveryCode(TOKEN, NEW_PASSWORD, "0123a-4567b-89abc-def01"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_INVALID_MFA_CODE"));
        assertThat(jdbc.queryForObject("SELECT used_at FROM recovery_codes WHERE user_id = ?", LocalDateTime.class, otherId)).isNull();
    }

    @Test
    void exactlyOneOfAuthenticatorCodeOrRecoveryCodeIsRequired() throws Exception {
        String both = "{\"token\":\"%s\",\"newPassword\":\"%s\",\"totpCode\":\"123456\",\"recoveryCode\":\"%s\"}"
                .formatted(TOKEN, NEW_PASSWORD, "0123a-4567b-89abc-def01");
        mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON).content(both))
                .andExpect(status().isBadRequest());
        String neither = "{\"token\":\"%s\",\"newPassword\":\"%s\"}".formatted(TOKEN, NEW_PASSWORD);
        mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON).content(neither))
                .andExpect(status().isBadRequest());
        mvc.perform(resetPasswordWithRecoveryCode(TOKEN, NEW_PASSWORD, "not-a-recovery-code")).andExpect(status().isBadRequest());

        assertThat(seller().getResetTokenHash()).isEqualTo(sha256(TOKEN));
    }

    @Test
    void passwordOutsideTwelveToSeventyTwoCharactersOrMalformedCodeIsRejected() throws Exception {
        mvc.perform(resetPassword(TOKEN, "too-short", "123456")).andExpect(status().isBadRequest());
        mvc.perform(resetPassword(TOKEN, "x".repeat(73), "123456")).andExpect(status().isBadRequest());
        mvc.perform(resetPassword(TOKEN, NEW_PASSWORD, "12345")).andExpect(status().isBadRequest());
        // 40 characters but 80 UTF-8 bytes: bcrypt rejects anything past 72 bytes
        mvc.perform(resetPassword(TOKEN, "ñ".repeat(40), "123456")).andExpect(status().isBadRequest());

        assertThat(seller().getResetTokenHash()).isEqualTo(sha256(TOKEN));
    }

    private org.springframework.test.web.servlet.ResultMatcher invalidResetToken() {
        return result -> {
            status().isBadRequest().match(result);
            jsonPath("$.code").value("AUTH_INVALID_RESET_TOKEN").match(result);
        };
    }

    private String requestNewLink() throws Exception {
        org.mockito.Mockito.clearInvocations(notificationService);
        mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"seller@example.com\"}")).andExpect(status().isAccepted());
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(notificationService).sendEmail(anyString(), anyString(), body.capture());
        return body.getValue().split("token=")[1].split("\\s")[0];
    }

    private String otpauthUriOf(MockHttpServletRequestBuilder verifyRequest) throws Exception {
        String body = mvc.perform(verifyRequest).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(body, "$.otpauthUri");
    }

    private String wrongCode() {
        return this.currentCode().equals("000000") ? "111111" : "000000";
    }

    private String currentCode() {
        byte[] secret = mfaSecretEncryptor.decrypt(HexFormat.of().parseHex(seller().getTotpSecretCiphertext()));
        return totpService.codeAt(secret, Instant.now());
    }

    private UserEntity seller() {
        return users.findById(sellerId).orElseThrow();
    }

    private static MockHttpServletRequestBuilder verifyResetToken(String token) {
        return post("/api/auth/verify-reset-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"%s\"}".formatted(token));
    }

    private static MockHttpServletRequestBuilder resetPassword(String token, String newPassword, String totpCode) {
        return post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"%s\",\"newPassword\":\"%s\",\"totpCode\":\"%s\"}".formatted(token, newPassword, totpCode));
    }

    private static MockHttpServletRequestBuilder resetPasswordWithRecoveryCode(String token, String newPassword, String recoveryCode) {
        return post("/api/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"%s\",\"newPassword\":\"%s\",\"recoveryCode\":\"%s\"}".formatted(token, newPassword, recoveryCode));
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available in the JDK", e);
        }
    }
}
