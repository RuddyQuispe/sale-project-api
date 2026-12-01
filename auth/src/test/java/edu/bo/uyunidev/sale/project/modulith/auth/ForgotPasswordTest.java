package edu.bo.uyunidev.sale.project.modulith.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import edu.bo.uyunidev.sale.project.modulith.auth.entity.UserEntity;
import edu.bo.uyunidev.sale.project.modulith.auth.repository.UserRepository;
import edu.bo.uyunidev.sale.project.modulith.notification.spec.NotificationService;

// Request authorization is not configured yet, so Boot's default security filter is bypassed here.
@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@Import(PostgresTestcontainer.class)
class ForgotPasswordTest {

    /** Same values as app.auth.password-reset-url and password-reset-token-ttl in the test application.yaml. */
    private static final String RESET_URL = "http://localhost:5173/reset-password";
    private static final Duration RESET_LINK_TTL = Duration.ofMinutes(30);
    /** Seeded by the V20261125_2 migration; kept so the cleanup does not fight Flyway. */
    private static final String SEEDED_ADMIN = "admin";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;
    @MockitoBean
    private NotificationService notificationService;

    private Long sellerId;

    @BeforeEach
    void createUser() {
        jdbc.update("DELETE FROM users WHERE username <> ?", SEEDED_ADMIN);
        sellerId = users.save(user("seller", "seller@example.com", true)).getId();
        users.save(user("former", "former@example.com", false));
    }

    @Test
    void knownEmailGetsSingleUseLinkWhoseTokenIsStoredOnlyAsHash() throws Exception {
        LocalDateTime before = LocalDateTime.now();

        mvc.perform(forgotPassword("seller@example.com")).andExpect(status().isAccepted());

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(notificationService).sendEmail(eq("seller@example.com"), eq("Reset your password"), body.capture());
        String token = tokenFromLink(body.getValue());

        var row = jdbc.queryForMap("SELECT reset_token_hash, reset_token_expires_at FROM users WHERE id = ?", sellerId);
        assertThat(row.get("reset_token_hash")).isEqualTo(sha256(token)).isNotEqualTo(token);
        assertThat(((Timestamp) row.get("reset_token_expires_at")).toLocalDateTime())
                .isCloseTo(before.plus(RESET_LINK_TTL), within(1, ChronoUnit.MINUTES));
    }

    @Test
    void emailIsSentOnlyAfterTheLinkIsCommitted() throws Exception {
        AtomicReference<String> committedHashWhenSent = new AtomicReference<>();
        doAnswer(invocation -> {
            // A separate connection sees only committed data
            try (Connection connection = dataSource.getConnection();
                    PreparedStatement query = connection.prepareStatement("SELECT reset_token_hash FROM users WHERE id = ?")) {
                query.setLong(1, sellerId);
                try (ResultSet row = query.executeQuery()) {
                    row.next();
                    committedHashWhenSent.set(row.getString(1));
                }
            }
            return null;
        }).when(notificationService).sendEmail(anyString(), anyString(), anyString());

        mvc.perform(forgotPassword("seller@example.com")).andExpect(status().isAccepted());

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(notificationService).sendEmail(anyString(), anyString(), body.capture());
        assertThat(committedHashWhenSent.get()).isEqualTo(sha256(tokenFromLink(body.getValue())));
    }

    @Test
    void emailIsMatchedIgnoringCase() throws Exception {
        mvc.perform(forgotPassword("Seller@Example.COM")).andExpect(status().isAccepted());

        verify(notificationService).sendEmail(eq("seller@example.com"), anyString(), anyString());
    }

    @Test
    void newRequestInvalidatesThePreviousUnusedLink() throws Exception {
        mvc.perform(forgotPassword("seller@example.com")).andExpect(status().isAccepted());
        mvc.perform(forgotPassword("seller@example.com")).andExpect(status().isAccepted());

        ArgumentCaptor<String> bodies = ArgumentCaptor.forClass(String.class);
        verify(notificationService, times(2)).sendEmail(anyString(), anyString(), bodies.capture());
        String firstToken = tokenFromLink(bodies.getAllValues().get(0));
        String secondToken = tokenFromLink(bodies.getAllValues().get(1));
        assertThat(storedResetHash(sellerId)).isEqualTo(sha256(secondToken)).isNotEqualTo(sha256(firstToken));
    }

    @Test
    void simultaneousRequestsLeaveExactlyOneEmailedLinkValid() throws Exception {
        int requests = 8;
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> request = () -> {
            start.await();
            return mvc.perform(forgotPassword("seller@example.com")).andReturn().getResponse().getStatus();
        };

        try (ExecutorService pool = Executors.newFixedThreadPool(requests)) {
            var responses = IntStream.range(0, requests).mapToObj(i -> pool.submit(request)).toList();
            start.countDown();
            for (Future<Integer> response : responses) {
                assertThat(response.get()).isEqualTo(202);
            }
        }

        ArgumentCaptor<String> bodies = ArgumentCaptor.forClass(String.class);
        verify(notificationService, times(requests)).sendEmail(anyString(), anyString(), bodies.capture());
        // Emails leave after each commit, so their order is not guaranteed; exactly one emailed link stays valid
        var emailedHashes = bodies.getAllValues().stream().map(body -> sha256(tokenFromLink(body))).toList();
        assertThat(emailedHashes).containsOnlyOnce(storedResetHash(sellerId));
    }

    @Test
    void unknownEmailGetsTheSameResponseAndNoEmail() throws Exception {
        mvc.perform(forgotPassword("nobody@example.com")).andExpect(status().isAccepted());

        verify(notificationService, never()).sendEmail(anyString(), anyString(), anyString());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE reset_token_hash IS NOT NULL", Integer.class)).isZero();
    }

    @Test
    void disabledUserGetsTheSameResponseAndNoEmail() throws Exception {
        mvc.perform(forgotPassword("former@example.com")).andExpect(status().isAccepted());

        verify(notificationService, never()).sendEmail(anyString(), anyString(), anyString());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE reset_token_hash IS NOT NULL", Integer.class)).isZero();
    }

    @Test
    void malformedEmailIsRejected() throws Exception {
        mvc.perform(forgotPassword("not-an-email")).andExpect(status().isBadRequest());

        verify(notificationService, never()).sendEmail(anyString(), anyString(), anyString());
    }

    private static UserEntity user(String username, String email, boolean enabled) {
        UserEntity user = new UserEntity();
        user.setUsername(username);
        user.setEmail(email);
        user.setEnabled(enabled);
        user.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        return user;
    }

    private static MockHttpServletRequestBuilder forgotPassword(String email) {
        return post("/api/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\"}".formatted(email));
    }

    private String storedResetHash(Long userId) {
        return jdbc.queryForObject("SELECT reset_token_hash FROM users WHERE id = ?", String.class, userId);
    }

    private static String tokenFromLink(String body) {
        String prefix = RESET_URL + "?token=";
        assertThat(body).contains(prefix);
        return body.substring(body.indexOf(prefix) + prefix.length()).split("\\s")[0];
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
