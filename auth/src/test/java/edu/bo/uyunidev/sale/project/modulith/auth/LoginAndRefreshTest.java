package edu.bo.uyunidev.sale.project.modulith.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.server.observation.ServerRequestObservationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.filter.ServerHttpObservationFilter;

import com.jayway.jsonpath.JsonPath;

import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.UserRepository;

@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
class LoginAndRefreshTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void createUser() {
        jdbc.update("DELETE FROM refresh_tokens");
        jdbc.update("DELETE FROM users WHERE username <> 'admin'");
        UserEntity user = new UserEntity();
        user.setUsername("seller");
        user.setEmail("seller@example.com");
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        users.save(user);
    }

    @Test
    void loginReturnsRfc6749TokenResponseAndRefreshCookie() throws Exception {
        mvc.perform(login("seller", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.token_type").value("Bearer"))
                .andExpect(jsonPath("$.expires_in").value(900))
                .andExpect(jsonPath("$.user.username").value("seller"))
                .andExpect(jsonPath("$.user.email").value("seller@example.com"))
                .andExpect(jsonPath("$.user.password_hash").doesNotExist())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.refresh_token").doesNotExist())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.startsWith("refresh_token="),
                        org.hamcrest.Matchers.containsString("Path=/api/auth"),
                        org.hamcrest.Matchers.containsString("Max-Age=604800"),
                        org.hamcrest.Matchers.containsString("Secure"),
                        org.hamcrest.Matchers.containsString("HttpOnly"),
                        org.hamcrest.Matchers.containsString("SameSite=Strict"))));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens", Integer.class)).isEqualTo(1);
    }

    @Test
    void refreshTokenIsStoredHashed() throws Exception {
        String refreshToken = refreshCookie(mvc.perform(login("seller", PASSWORD)).andReturn());

        String stored = jdbc.queryForObject("SELECT token_hash FROM refresh_tokens", String.class);
        assertThat(stored).isNotEqualTo(refreshToken).hasSize(64);
    }

    @Test
    void loginWithWrongPasswordIsUnauthorizedProblem() throws Exception {
        mvc.perform(login("seller", "wrong-password"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Invalid username or password"))
                .andExpect(jsonPath("$.code").value("AUTH_INVALID_CREDENTIALS"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void loginWithUnknownUserGetsSameAnswerAsWrongPassword() throws Exception {
        mvc.perform(login("nobody", PASSWORD))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid username or password"));
    }

    @Test
    void userWithoutPasswordCannotLogin() throws Exception {
        // The seeded admin has no password until it completes the reset flow
        mvc.perform(login("admin", ""))
                .andExpect(status().isBadRequest());
        mvc.perform(login("admin", "anything"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void disabledUserCannotLogin() throws Exception {
        jdbc.update("UPDATE users SET enabled = false WHERE username = 'seller'");

        mvc.perform(login("seller", PASSWORD))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginRequiresUsernameAndPassword() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void refreshRotatesTheRefreshToken() throws Exception {
        String first = refreshCookie(mvc.perform(login("seller", PASSWORD)).andReturn());

        MvcResult refreshed = mvc.perform(refresh(first))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.token_type").value("Bearer"))
                .andExpect(jsonPath("$.user.username").value("seller"))
                .andReturn();

        String second = refreshCookie(refreshed);
        assertThat(second).isNotEqualTo(first);
        mvc.perform(refresh(second)).andExpect(status().isOk());
    }

    @Test
    void reusingARotatedRefreshTokenRevokesAllSessionsOfTheUser() throws Exception {
        String first = refreshCookie(mvc.perform(login("seller", PASSWORD)).andReturn());
        String second = refreshCookie(mvc.perform(refresh(first)).andReturn());

        mvc.perform(refresh(first))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Invalid or expired refresh token"))
                .andExpect(jsonPath("$.code").value("AUTH_INVALID_REFRESH_TOKEN"));
        mvc.perform(refresh(second)).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredRefreshTokenIsRejected() throws Exception {
        String token = refreshCookie(mvc.perform(login("seller", PASSWORD)).andReturn());
        jdbc.update("UPDATE refresh_tokens SET expires_at = TIMESTAMP '2000-01-01 00:00:00'");

        mvc.perform(refresh(token)).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshWithoutCookieIsRejected() throws Exception {
        mvc.perform(post("/api/auth/refresh")).andExpect(status().isUnauthorized());
        mvc.perform(refresh("not-a-real-token")).andExpect(status().isUnauthorized());
    }

    /** Works with the cookie alone: the access token may already be expired when the user logs out. */
    @Test
    void logoutRevokesTheSessionAndClearsTheCookie() throws Exception {
        String token = refreshCookie(mvc.perform(login("seller", PASSWORD)).andReturn());

        mvc.perform(logout(token))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.startsWith("refresh_token=;"),
                        org.hamcrest.Matchers.containsString("Path=/api/auth"),
                        org.hamcrest.Matchers.containsString("Max-Age=0"),
                        org.hamcrest.Matchers.containsString("Secure"),
                        org.hamcrest.Matchers.containsString("HttpOnly"),
                        org.hamcrest.Matchers.containsString("SameSite=Strict"))));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE revoked_at IS NOT NULL", Integer.class)).isEqualTo(1);
        mvc.perform(refresh(token)).andExpect(status().isUnauthorized());
    }

    /** The client always ends logged out, whatever state its cookie was in. */
    @Test
    void logoutIsIdempotent() throws Exception {
        String token = refreshCookie(mvc.perform(login("seller", PASSWORD)).andReturn());

        mvc.perform(logout(token)).andExpect(status().isNoContent());
        mvc.perform(logout(token)).andExpect(status().isNoContent());
        mvc.perform(logout("not-a-real-token")).andExpect(status().isNoContent());
        mvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")));
    }

    /** Only this session ends; the user's other devices keep theirs. */
    @Test
    void logoutKeepsOtherSessionsOfTheUser() throws Exception {
        String laptop = refreshCookie(mvc.perform(login("seller", PASSWORD)).andReturn());
        String phone = refreshCookie(mvc.perform(login("seller", PASSWORD)).andReturn());

        mvc.perform(logout(laptop)).andExpect(status().isNoContent());

        mvc.perform(refresh(phone)).andExpect(status().isOk());
    }

    /** The session id travels in the sid claim: a refresh keeps it, a new login starts another session. */
    @Test
    void refreshKeepsTheSessionIdAndANewLoginStartsAnotherOne() throws Exception {
        MvcResult loggedIn = mvc.perform(login("seller", PASSWORD)).andReturn();
        String sessionId = claimOf(loggedIn, "sid");

        MvcResult refreshed = mvc.perform(refresh(refreshCookie(loggedIn))).andExpect(status().isOk()).andReturn();
        String otherSessionId = claimOf(mvc.perform(login("seller", PASSWORD)).andReturn(), "sid");

        assertThat(sessionId).isNotBlank();
        assertThat(claimOf(refreshed, "sid")).isEqualTo(sessionId);
        assertThat(otherSessionId).isNotEqualTo(sessionId);
        assertThat(jdbc.queryForList("SELECT DISTINCT session_id::text FROM refresh_tokens", String.class))
                .containsExactlyInAnyOrder(sessionId, otherSessionId);
    }

    /** Login and refresh carry no access token, so they tag their own trace with the session they open or keep. */
    @Test
    void loginAndRefreshTagTheirTraceWithTheSessionAndUser() throws Exception {
        ServerRequestObservationContext loginTrace = trace();
        MvcResult loggedIn = mvc.perform(login("seller", PASSWORD)
                        .requestAttr(ServerHttpObservationFilter.CURRENT_OBSERVATION_CONTEXT_ATTRIBUTE, loginTrace))
                .andExpect(status().isOk())
                .andReturn();
        ServerRequestObservationContext refreshTrace = trace();
        mvc.perform(refresh(refreshCookie(loggedIn))
                        .requestAttr(ServerHttpObservationFilter.CURRENT_OBSERVATION_CONTEXT_ATTRIBUTE, refreshTrace))
                .andExpect(status().isOk());

        for (ServerRequestObservationContext trace : java.util.List.of(loginTrace, refreshTrace)) {
            assertThat(trace.getHighCardinalityKeyValue("session.id").getValue()).isEqualTo(claimOf(loggedIn, "sid"));
            assertThat(trace.getHighCardinalityKeyValue("user.id").getValue()).isEqualTo(claimOf(loggedIn, "sub"));
        }
    }

    /** Requests with an access token are tagged by the security chain, after the token is validated. */
    @Test
    void authenticatedRequestsTagTheirTraceWithTheSessionAndUserOfTheToken() throws Exception {
        MvcResult loggedIn = mvc.perform(login("seller", PASSWORD)).andExpect(status().isOk()).andReturn();
        String accessToken = JsonPath.read(loggedIn.getResponse().getContentAsString(), "$.access_token");
        ServerRequestObservationContext probeTrace = trace();

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/probe")
                        .header("Authorization", "Bearer " + accessToken)
                        .requestAttr(ServerHttpObservationFilter.CURRENT_OBSERVATION_CONTEXT_ATTRIBUTE, probeTrace))
                .andExpect(status().isOk());

        assertThat(probeTrace.getHighCardinalityKeyValue("session.id").getValue()).isEqualTo(claimOf(loggedIn, "sid"));
        assertThat(probeTrace.getHighCardinalityKeyValue("user.id").getValue()).isEqualTo(claimOf(loggedIn, "sub"));
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder logout(String token) {
        return post("/api/auth/logout").cookie(new Cookie("refresh_token", token));
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder login(
            String username, String password) {
        return post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username": "%s", "password": "%s"}""".formatted(username, password));
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder refresh(String token) {
        return post("/api/auth/refresh").cookie(new Cookie("refresh_token", token));
    }

    private static String refreshCookie(MvcResult result) {
        Cookie cookie = result.getResponse().getCookie("refresh_token");
        assertThat(cookie).as("refresh_token cookie").isNotNull();
        return cookie.getValue();
    }

    /** Reads a claim from the payload of the access token in the response. */
    private static String claimOf(MvcResult result, String claim) throws Exception {
        String accessToken = JsonPath.read(result.getResponse().getContentAsString(), "$.access_token");
        String payload = new String(Base64.getUrlDecoder().decode(accessToken.split("\\.")[1]), StandardCharsets.UTF_8);
        return JsonPath.read(payload, "$." + claim);
    }

    private static ServerRequestObservationContext trace() {
        return new ServerRequestObservationContext(new MockHttpServletRequest(), new MockHttpServletResponse());
    }
}
