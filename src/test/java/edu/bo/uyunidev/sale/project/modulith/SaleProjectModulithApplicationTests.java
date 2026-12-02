package edu.bo.uyunidev.sale.project.modulith;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

// Main config has no secrets on purpose; the dev profile supplies local ones
@SpringBootTest
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class SaleProjectModulithApplicationTests {

    @Autowired
    private Environment environment;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void contextLoads() {
    }

    /** JavaMail waits forever by default; a stalled SMTP server would pin the async sender threads. */
    @Test
    void smtpCallsAreBoundedByTimeouts() {
        // Spring Boot copies spring.mail.properties.* into the JavaMailSender session
        assertThat(environment.getProperty("spring.mail.properties.mail.smtp.connectiontimeout")).isEqualTo("5000");
        assertThat(environment.getProperty("spring.mail.properties.mail.smtp.timeout")).isEqualTo("5000");
        assertThat(environment.getProperty("spring.mail.properties.mail.smtp.writetimeout")).isEqualTo("5000");
    }

    /** Events are stored with the transaction that publishes them, so a crash after commit does not lose them. */
    @Test
    void eventPublicationTableIsCreated() {
        assertThat(this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM event_publication", Integer.class)).isZero();
    }
}
