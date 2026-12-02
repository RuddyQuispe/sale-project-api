package edu.bo.uyunidev.sale.project.modulith.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.web.util.UriComponentsBuilder;

class TotpServiceTest {

    /** RFC 6238 appendix B uses this ASCII seed for its HMAC-SHA1 test vectors. */
    private static final byte[] RFC_SEED = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);
    private static final Instant NOW = Instant.parse("2026-11-25T12:00:10Z");

    private final TotpService totp = new TotpService();

    /** RFC 6238 appendix B publishes 8-digit codes; authenticator apps show their last 6 digits. */
    @ParameterizedTest
    @CsvSource({
            "59,          287082",
            "1111111109,  081804",
            "1111111111,  050471",
            "1234567890,  005924",
            "2000000000,  279037",
            "20000000000, 353130"})
    void matchesRfc6238TestVectors(long epochSeconds, String expectedCode) {
        assertThat(totp.codeAt(RFC_SEED, Instant.ofEpochSecond(epochSeconds))).isEqualTo(expectedCode);
    }

    @Test
    void codeChangesEveryThirtySeconds() {
        assertThat(totp.codeAt(RFC_SEED, Instant.ofEpochSecond(0)))
                .isEqualTo(totp.codeAt(RFC_SEED, Instant.ofEpochSecond(29)))
                .isNotEqualTo(totp.codeAt(RFC_SEED, Instant.ofEpochSecond(30)));
    }

    @Test
    void otpauthUriCarriesUnpaddedBase32SecretAndEncodedNames() {
        URI uri = URI.create(totp.otpauthUri("Sale Project", "seller", RFC_SEED));

        assertThat(uri.getScheme()).isEqualTo("otpauth");
        assertThat(uri.getHost()).isEqualTo("totp");
        assertThat(uri.getRawPath()).isEqualTo("/Sale%20Project:seller");
        var query = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
        assertThat(query.getFirst("secret")).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
        assertThat(query.getFirst("issuer")).isEqualTo("Sale%20Project");
        assertThat(query.getFirst("algorithm")).isEqualTo("SHA1");
        assertThat(query.getFirst("digits")).isEqualTo("6");
        assertThat(query.getFirst("period")).isEqualTo("30");
        assertThat(totp.otpauthUri("I", "a", "foobar".getBytes(StandardCharsets.US_ASCII))).contains("secret=MZXW6YTBOI&");
    }

    @Test
    void acceptsCodeOfCurrentPreviousAndNextStepAndReturnsItsStep() {
        long step = NOW.getEpochSecond() / 30;

        assertThat(totp.verify(RFC_SEED, totp.codeAt(RFC_SEED, NOW.minusSeconds(30)), null, NOW)).hasValue(step - 1);
        assertThat(totp.verify(RFC_SEED, totp.codeAt(RFC_SEED, NOW), null, NOW)).hasValue(step);
        assertThat(totp.verify(RFC_SEED, totp.codeAt(RFC_SEED, NOW.plusSeconds(30)), null, NOW)).hasValue(step + 1);
    }

    @Test
    void rejectsCodeOutsideTheWindowAndMalformedCodes() {
        assertThat(totp.verify(RFC_SEED, totp.codeAt(RFC_SEED, NOW.minusSeconds(60)), null, NOW)).isEmpty();
        assertThat(totp.verify(RFC_SEED, totp.codeAt(RFC_SEED, NOW.plusSeconds(60)), null, NOW)).isEmpty();
        assertThat(totp.verify(RFC_SEED, "12345", null, NOW)).isEmpty();
        assertThat(totp.verify(RFC_SEED, "abcdef", null, NOW)).isEmpty();
        assertThat(totp.verify(RFC_SEED, null, null, NOW)).isEmpty();
    }

    @Test
    void codeOfAnAlreadyUsedOrOlderStepIsRejected() {
        long step = NOW.getEpochSecond() / 30;

        assertThat(totp.verify(RFC_SEED, totp.codeAt(RFC_SEED, NOW), step, NOW)).isEmpty();
        assertThat(totp.verify(RFC_SEED, totp.codeAt(RFC_SEED, NOW.minusSeconds(30)), step, NOW)).isEmpty();
        assertThat(totp.verify(RFC_SEED, totp.codeAt(RFC_SEED, NOW.plusSeconds(30)), step, NOW)).hasValue(step + 1);
    }

    @Test
    void newSecretsAreTwentyRandomBytes() {
        assertThat(totp.newSecret()).hasSize(20).isNotEqualTo(totp.newSecret());
    }
}
