package edu.bo.uyunidev.sale.project.modulith;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

// Main config has no secrets on purpose; the dev profile supplies local ones
@SpringBootTest
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class SaleProjectModulithApplicationTests {

    @Autowired
    private Environment environment;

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
}
