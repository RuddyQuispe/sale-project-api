package edu.bo.uyunidev.sale.project.modulith.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.function.Consumer;

import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;

import jakarta.servlet.http.Cookie;

import com.jayway.jsonpath.JsonPath;

import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
class ApiSecurityTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JdbcTemplate jdbc;
    @Value("${app.security.jwt.secret}")
    private String secret;
    @Value("${app.security.jwt.issuer}")
    private String issuer;
    @Value("${app.security.jwt.audience}")
    private String audience;

    private Long userId;

    @BeforeEach
    void createUser() {
        this.jdbc.update("DELETE FROM refresh_tokens");
        this.jdbc.update("DELETE FROM users WHERE username <> 'admin'");
        UserEntity user = new UserEntity();
        user.setUsername("seller");
        user.setEmail("seller@example.com");
        user.setPasswordHash(this.passwordEncoder.encode(PASSWORD));
        user.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        this.userId = this.users.save(user).getId();
    }

    @Test
    void requestWithoutTokenIsUnauthorized() throws Exception {
        this.mvc.perform(get("/api/probe"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, org.hamcrest.Matchers.startsWith("Bearer")));
    }

    /** Replaces Spring Boot's default HTTP Basic login, which must no longer open the API. */
    @Test
    void basicCredentialsAreNotAccepted() throws Exception {
        String basic = Base64.getEncoder().encodeToString(("seller:" + PASSWORD).getBytes());
        this.mvc.perform(get("/api/probe").header(HttpHeaders.AUTHORIZATION, "Basic " + basic))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void accessTokenFromLoginAuthenticatesTheUser() throws Exception {
        String body = this.mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"seller\",\"password\":\"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(body, "$.access_token");

        this.mvc.perform(get("/api/probe").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(content().string(String.valueOf(this.userId)));
    }

    /** Auth endpoints that start a session or recover an account work without a token and without CSRF. */
    @Test
    void publicAuthEndpointsNeedNoToken() throws Exception {
        this.mvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@example.com\"}"))
                .andExpect(status().isAccepted());
        this.mvc.perform(post("/api/auth/refresh")).andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(HttpHeaders.WWW_AUTHENTICATE));
    }

    @Test
    void validTokenIsAccepted() throws Exception {
        this.mvc.perform(get("/api/probe").header(HttpHeaders.AUTHORIZATION, this.bearer(this.secret, "at+jwt", claims -> {
                })))
                .andExpect(status().isOk());
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        Instant past = Instant.now().minus(1, ChronoUnit.HOURS);
        this.expectRejected(this.bearer(this.secret, "at+jwt", claims -> claims.issuedAt(past.minusSeconds(900)).expiresAt(past)));
    }

    @Test
    void tokenForAnotherAudienceIsRejected() throws Exception {
        this.expectRejected(this.bearer(this.secret, "at+jwt", claims -> claims.audience(List.of("another-client"))));
    }

    @Test
    void tokenFromAnotherIssuerIsRejected() throws Exception {
        this.expectRejected(this.bearer(this.secret, "at+jwt", claims -> claims.issuer("another-issuer")));
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() throws Exception {
        String otherKey = Base64.getEncoder().encodeToString("another-key-of-at-least-32-bytes!".getBytes());
        this.expectRejected(this.bearer(otherKey, "at+jwt", claims -> {
        }));
    }

    /** RFC 9068: only access tokens are accepted, not other JWTs signed with the same key. */
    @Test
    void jwtThatIsNotAnAccessTokenIsRejected() throws Exception {
        this.expectRejected(this.bearer(this.secret, "JWT", claims -> {
        }));
    }

    /** SPA interceptors attach the Bearer header to every call; an expired one must not block logging out. */
    @Test
    void logoutWorksWithAnExpiredAccessTokenInTheHeader() throws Exception {
        Cookie refreshCookie = this.mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"seller\",\"password\":\"%s\"}".formatted(PASSWORD)))
                .andReturn().getResponse().getCookie("refresh_token");
        Instant past = Instant.now().minus(1, ChronoUnit.HOURS);
        String expired = this.bearer(this.secret, "at+jwt", claims -> claims.issuedAt(past.minusSeconds(900)).expiresAt(past));

        this.mvc.perform(post("/api/auth/logout").cookie(refreshCookie).header(HttpHeaders.AUTHORIZATION, expired))
                .andExpect(status().isNoContent());

        this.mvc.perform(post("/api/auth/refresh").cookie(refreshCookie)).andExpect(status().isUnauthorized());
    }

    private void expectRejected(String authorization) throws Exception {
        this.mvc.perform(get("/api/probe").header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isUnauthorized());
    }

    /** A token like the ones login issues; {@code change} alters one claim. */
    private String bearer(String base64Key, String type, Consumer<JwtClaimsSet.Builder> change) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(this.issuer)
                .subject(String.valueOf(this.userId))
                .audience(List.of(this.audience))
                .issuedAt(now)
                .expiresAt(now.plus(15, ChronoUnit.MINUTES))
                .id("test-token");
        change.accept(claims);
        NimbusJwtEncoder encoder = NimbusJwtEncoder
                .withSecretKey(new SecretKeySpec(Base64.getDecoder().decode(base64Key), "HmacSHA256")).build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type(type).build();
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }
}
