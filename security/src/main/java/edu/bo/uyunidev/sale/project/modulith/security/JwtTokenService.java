package edu.bo.uyunidev.sale.project.modulith.security;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import lombok.RequiredArgsConstructor;

/**
 * Issues access tokens following the JWT profile for OAuth 2.0 access tokens (RFC 9068).
 *
 * <p>A JWT has three Base64URL parts separated by dots: {@code header.payload.signature}.
 * <ul>
 *   <li><b>header</b>: how the token was signed and what kind of token it is.</li>
 *   <li><b>payload</b>: the claims, i.e. statements about the user and the token itself.</li>
 *   <li><b>signature</b>: HMAC-SHA256 of {@code header.payload} with the server's secret key.
 *       Anyone can read header and payload (they are only encoded, NOT encrypted), but nobody without
 *       the key can change them without breaking the signature. Never put secrets in the payload.</li>
 * </ul>
 */
@RequiredArgsConstructor
public class JwtTokenService {

    private final JwtEncoder encoder;
    private final JwtProperties properties;

    /**
     * @param subject   the user id; it becomes the {@code sub} claim
     * @param sessionId the id of the login session; it becomes the {@code sid} claim
     */
    public AccessToken issueAccessToken(String subject, String sessionId) {
        // JWT dates are seconds since 1970-01-01T00:00:00Z (RFC 7519 "NumericDate"), so they are Instants
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(this.properties.accessTokenTtl());

        // ===== PART 1: HEADER -> {"alg":"HS256","typ":"at+jwt"} =====
        // alg: HMAC with SHA-256, a symmetric algorithm: the same secret key signs and verifies.
        // typ: kind of token. RFC 9068 requires "at+jwt" so an access token cannot be confused
        // with other JWTs (for example an OpenID Connect ID token) signed with the same key.
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256)
                .type("at+jwt").build();

        // ===== PART 2: PAYLOAD (claims) -> {"iss":...,"sub":...,"aud":[...],"iat":...,"exp":...,"jti":...,"sid":...} =====
        // The three-letter names are "registered claims" defined by RFC 7519.
        JwtClaimsSet claims = JwtClaimsSet.builder()
                // iss (issuer): who created the token. A receiver rejects tokens from an unknown issuer.
                .issuer(this.properties.issuer())
                // sub (subject): who the token is about, here the user id. Prefer a stable id over the
                // username, because a username can change and is personal data.
                .subject(subject)
                // aud (audience): who the token is meant for. The API rejects tokens issued for another client.
                .audience(List.of(this.properties.audience()))
                // iat (issued at): when it was created.
                .issuedAt(issuedAt)
                // exp (expiration): after this instant the token is no longer accepted. It is short-lived
                // (minutes) because a JWT cannot be revoked once issued; the refresh token renews it.
                .expiresAt(expiresAt)
                // jti (JWT id): unique id of this token, useful for auditing or for a deny list.
                .id(UUID.randomUUID().toString())
                // sid (session id, from OpenID Connect): the login this token belongs to. It stays the same across
                // refreshes, so the traces of one session can be grouped. It identifies, it does not authenticate.
                .claim("sid", sessionId)
                .build();

        // ===== PART 3: SIGNATURE =====
        // It has no fields: it is HMAC-SHA256(base64url(header) + "." + base64url(payload), secret key).
        // encode() serializes header and payload, computes the signature and joins the three parts:
        // header.payload.signature
        String value = this.encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(value, expiresAt, this.properties.accessTokenTtl());
    }
}
