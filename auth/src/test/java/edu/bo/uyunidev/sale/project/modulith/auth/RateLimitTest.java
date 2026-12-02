package edu.bo.uyunidev.sale.project.modulith.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.UserRepository;

/** Each test uses its own client address, so the counters of one test never affect another. */
@SpringBootTest(properties = {"app.security.rate-limit.requests=3", "app.security.rate-limit.window=1m"})
@AutoConfigureMockMvc
@Import(PostgresTestcontainer.class)
class RateLimitTest {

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
        this.jdbc.update("DELETE FROM refresh_tokens");
        this.jdbc.update("DELETE FROM users WHERE username <> 'admin'");
        UserEntity user = new UserEntity();
        user.setUsername("seller");
        user.setEmail("seller@example.com");
        user.setPasswordHash(this.passwordEncoder.encode(PASSWORD));
        user.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        this.users.save(user);
    }

    /** Once over the limit even the right password is refused, so guessing cannot continue. */
    @Test
    void loginAttemptsOverTheLimitAreRefused() throws Exception {
        for (int attempt = 0; attempt < 3; attempt++) {
            this.mvc.perform(login("10.0.0.1", "wrong-password")).andExpect(status().isUnauthorized());
        }

        this.mvc.perform(login("10.0.0.1", PASSWORD))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, Matchers.matchesPattern("[1-9]\\d?")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.code").value("AUTH_RATE_LIMITED"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    @Test
    void anotherClientKeepsItsOwnLimit() throws Exception {
        for (int attempt = 0; attempt < 4; attempt++) {
            this.mvc.perform(login("10.0.0.2", "wrong-password"));
        }

        this.mvc.perform(login("10.0.0.3", PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void eachPublicEndpointHasItsOwnLimit() throws Exception {
        for (int attempt = 0; attempt < 4; attempt++) {
            this.mvc.perform(login("10.0.0.4", "wrong-password"));
        }

        this.mvc.perform(post("/api/auth/forgot-password")
                        .with(from("10.0.0.4"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@example.com\"}"))
                .andExpect(status().isAccepted());
    }

    @Test
    void forgotPasswordIsLimitedToo() throws Exception {
        MockHttpServletRequestBuilder forgot = post("/api/auth/forgot-password")
                .with(from("10.0.0.5"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"nobody@example.com\"}");
        for (int attempt = 0; attempt < 3; attempt++) {
            this.mvc.perform(forgot).andExpect(status().isAccepted());
        }

        this.mvc.perform(forgot).andExpect(status().isTooManyRequests());
    }

    /**
     * Only endpoints with something to guess are limited. A refresh token is 256 random bits, and limiting refresh
     * would log out users that share one address (office NAT, proxy).
     */
    @Test
    void refreshLogoutAndProtectedEndpointsAreNotLimited() throws Exception {
        for (int attempt = 0; attempt < 5; attempt++) {
            this.mvc.perform(post("/api/auth/refresh").with(from("10.0.0.6"))).andExpect(status().isUnauthorized());
            this.mvc.perform(post("/api/auth/logout").with(from("10.0.0.6"))).andExpect(status().isNoContent());
            this.mvc.perform(get("/api/probe").with(from("10.0.0.6"))).andExpect(status().isUnauthorized());
        }
    }

    /** Without CORS headers the browser hides the 429 from the Angular client. */
    @Test
    void refusalCarriesCorsHeadersForTheAngularClient() throws Exception {
        for (int attempt = 0; attempt < 3; attempt++) {
            this.mvc.perform(login("10.0.0.7", "wrong-password"));
        }

        this.mvc.perform(login("10.0.0.7", PASSWORD).header(HttpHeaders.ORIGIN, "http://localhost:4200"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200"));
    }

    private static MockHttpServletRequestBuilder login(String clientAddress, String password) {
        return post("/api/auth/login")
                .with(from(clientAddress))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"seller\",\"password\":\"%s\"}".formatted(password));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor from(String clientAddress) {
        return request -> {
            request.setRemoteAddr(clientAddress);
            return request;
        };
    }
}
