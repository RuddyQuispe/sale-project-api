package edu.bo.uyunidev.sale.project.modulith.security;

import java.time.Duration;
import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT settings read from {@code app.security.jwt.*}.
 *
 * @param issuer         value of the {@code iss} claim
 * @param audience       value of the {@code aud} claim
 * @param secret         Base64-encoded HMAC key, at least 256 bits (required by HS256)
 * @param accessTokenTtl lifetime of an access token
 */
@ConfigurationProperties("app.security.jwt")
public record JwtProperties(String issuer, String audience, String secret, Duration accessTokenTtl) {

    private static final int MIN_KEY_BYTES = 32;

    public JwtProperties {
        if (secret == null || Base64.getDecoder().decode(secret).length < MIN_KEY_BYTES) {
            throw new IllegalArgumentException("app.security.jwt.secret must be a Base64 key of at least 256 bits");
        }
    }

    SecretKey signingKey() {
        return new SecretKeySpec(Base64.getDecoder().decode(secret), "HmacSHA256");
    }
}
