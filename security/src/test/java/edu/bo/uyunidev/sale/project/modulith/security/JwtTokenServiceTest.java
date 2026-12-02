package edu.bo.uyunidev.sale.project.modulith.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtTypeValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class JwtTokenServiceTest {

    private static final String SECRET = Base64.getEncoder().encodeToString(new byte[32]);
    private static final Duration TTL = Duration.ofMinutes(15);

    private final JwtProperties properties = new JwtProperties("sale-project-api", "sale-project-web", SECRET, TTL);

    private final JwtTokenService service =
            new JwtTokenService(SecurityBeansConfiguration.jwtEncoder(properties), properties);

    @Test
    void issuesSignedAccessTokenFollowingRfc9068() {
        Instant before = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        AccessToken token = service.issueAccessToken("42", "session-1");
        Jwt jwt = decode(token);

        assertThat(jwt.getHeaders()).containsEntry("typ", "at+jwt");
        assertThat(jwt.getSubject()).isEqualTo("42");
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("sale-project-api");
        assertThat(jwt.getAudience()).containsExactly("sale-project-web");
        assertThat(jwt.getIssuedAt()).isBetween(before, Instant.now());
        assertThat(jwt.getExpiresAt()).isEqualTo(jwt.getIssuedAt().plus(TTL));
        assertThat(jwt.getId()).isNotBlank();
        assertThat(jwt.getClaimAsString("sid")).isEqualTo("session-1");
        assertThat(jwt.getClaims()).doesNotContainKey("roles");
        assertThat(token.expiresIn()).isEqualTo(TTL);
    }

    @Test
    void eachTokenHasUniqueId() {
        Jwt first = decode(service.issueAccessToken("42", "session-1"));
        Jwt second = decode(service.issueAccessToken("42", "session-1"));

        assertThat(first.getId()).isNotEqualTo(second.getId());
    }

    @Test
    void rejectsSecretShorterThan256Bits() {
        String shortSecret = Base64.getEncoder().encodeToString(new byte[16]);

        assertThatThrownBy(() -> new JwtProperties("iss", "aud", shortSecret, TTL))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("256 bits");
    }

    private Jwt decode(AccessToken token) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(properties.signingKey())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(new JwtTypeValidator("at+jwt"));
        return decoder.decode(token.value());
    }
}
