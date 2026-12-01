package edu.bo.uyunidev.sale.project.modulith.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.OptionalLong;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.web.util.UriUtils;

/**
 * RFC 6238 time-based one-time passwords, the codes shown by Google Authenticator, Microsoft Authenticator,
 * Authy and similar apps. Stateless: the caller stores the secret and the last accepted step.
 */
public class TotpService {

    private static final int PERIOD_SECONDS = 30;
    private static final int DIGITS = 6;
    private static final String ALGORITHM = "SHA1";
    /** Accepts the previous and next step too, tolerating a phone clock up to 30 seconds off. */
    private static final int TOLERATED_STEPS = 1;
    private static final char[] BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    public byte[] newSecret() {
        // RFC 4226 recommends 160 bits, the output size of HMAC-SHA1
        byte[] secret = new byte[20];
        RANDOM.nextBytes(secret);
        return secret;
    }

    /** Key URI that authenticator apps read from a QR code: otpauth://totp/Issuer:account?secret=...&issuer=... */
    public String otpauthUri(String issuer, String account, byte[] secret) {
        // RFC 4648 Base32 without padding, the secret encoding the otpauth URI expects
        StringBuilder base32 = new StringBuilder();
        int buffer = 0;
        int bitsInBuffer = 0;
        for (byte b : secret) {
            buffer = (buffer << Byte.SIZE) | (b & 0xff);
            bitsInBuffer += Byte.SIZE;
            while (bitsInBuffer >= 5) {
                base32.append(BASE32_ALPHABET[(buffer >> (bitsInBuffer - 5)) & 0x1f]);
                bitsInBuffer -= 5;
            }
        }
        if (bitsInBuffer > 0) {
            base32.append(BASE32_ALPHABET[(buffer << (5 - bitsInBuffer)) & 0x1f]);
        }
        String encodedIssuer = UriUtils.encode(issuer, StandardCharsets.UTF_8);
        String encodedAccount = UriUtils.encode(account, StandardCharsets.UTF_8);
        return "otpauth://totp/%s:%s?secret=%s&issuer=%s&algorithm=%s&digits=%d&period=%d".formatted(
                encodedIssuer, encodedAccount, base32, encodedIssuer, ALGORITHM, DIGITS, PERIOD_SECONDS);
    }

    /**
     * @param lastUsedStep step of the last accepted code, or null if none was accepted yet
     * @return the step of the accepted code, which the caller stores as the new lastUsedStep; empty when the code
     *         is malformed, wrong, outside the window, or not newer than lastUsedStep (so each code works only once)
     */
    public OptionalLong verify(byte[] secret, String code, Long lastUsedStep, Instant now) {
        if (code == null || !code.matches("\\d{" + DIGITS + "}")) {
            return OptionalLong.empty();
        }
        long currentStep = now.getEpochSecond() / PERIOD_SECONDS;
        long oldestUsableStep = lastUsedStep == null ? Long.MIN_VALUE : lastUsedStep + 1;
        byte[] given = code.getBytes(StandardCharsets.US_ASCII);

        for (long step = Math.max(currentStep - TOLERATED_STEPS, oldestUsableStep); step <= currentStep + TOLERATED_STEPS; step++) {
            // Constant-time comparison, so response time does not leak how many digits matched
            if (MessageDigest.isEqual(this.codeAtStep(secret, step).getBytes(StandardCharsets.US_ASCII), given)) {
                return OptionalLong.of(step);
            }
        }
        return OptionalLong.empty();
    }

    /** Code an authenticator app shows at that instant. TOTP is defined on Unix time, hence an Instant. */
    public String codeAt(byte[] secret, Instant instant) {
        return this.codeAtStep(secret, instant.getEpochSecond() / PERIOD_SECONDS);
    }

    /** RFC 4226 section 5.3: HMAC of the step, dynamic truncation, then the last {@value #DIGITS} decimal digits. */
    private String codeAtStep(byte[] secret, long step) {
        byte[] hmac;
        try {
            Mac mac = Mac.getInstance("Hmac" + ALGORITHM);
            mac.init(new SecretKeySpec(secret, mac.getAlgorithm()));
            hmac = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(step).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA1 is always available in the JDK", e);
        }
        int offset = hmac[hmac.length - 1] & 0x0f;
        int binary = ByteBuffer.wrap(hmac, offset, Integer.BYTES).getInt() & 0x7fffffff;
        return String.format("%0" + DIGITS + "d", binary % (int) Math.pow(10, DIGITS));
    }
}
