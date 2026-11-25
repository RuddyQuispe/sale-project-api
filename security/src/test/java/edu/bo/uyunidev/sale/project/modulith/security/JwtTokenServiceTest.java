package edu.bo.uyunidev.sale.project.modulith.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtTypeValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class JwtTokenServiceTest {

    private static final String SECRET = Base64.getEncoder().encodeToString(new byte[32]);
    private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");

    private final JwtProperties properties =
            new JwtProperties("sale-project-api", "sale-project-web", SECRET, Duration.ofMinutes(15));

    private final JwtTokenService service = new JwtTokenService(
            SecurityBeansConfiguration.jwtEncoder(properties), properties, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void issuesSignedAccessTokenFollowingRfc9068() {
        AccessToken token = service.issueAccessToken("42", List.of("ADMIN"));

        Jwt jwt = decode(token);

        assertThat(jwt.getHeaders()).containsEntry("typ", "at+jwt");
        assertThat(jwt.getSubject()).isEqualTo("42");
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("sale-project-api");
        assertThat(jwt.getAudience()).containsExactly("sale-project-web");
        assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
        assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        assertThat(jwt.getId()).isNotBlank();
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("ADMIN");
        assertThat(token.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        assertThat(token.expiresIn()).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void eachTokenHasUniqueId() {
        Jwt first = decode(service.issueAccessToken("42", List.of()));
        Jwt second = decode(service.issueAccessToken("42", List.of()));

        assertThat(first.getId()).isNotEqualTo(second.getId());
    }

    @Test
    void rejectsSecretShorterThan256Bits() {
        String shortSecret = Base64.getEncoder().encodeToString(new byte[16]);

        assertThatThrownBy(() -> new JwtProperties("iss", "aud", shortSecret, Duration.ofMinutes(15)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("256 bits");
    }

    private Jwt decode(AccessToken token) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(properties.signingKey())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        // Only the RFC 9068 type is checked: the fixed test clock makes time-based validators irrelevant
        decoder.setJwtValidator(new JwtTypeValidator("at+jwt"));
        return decoder.decode(token.value());
    }
}
