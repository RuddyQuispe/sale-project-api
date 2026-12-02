package edu.bo.uyunidev.sale.project.modulith;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.ActiveProfiles;

// Main config has no secrets on purpose; the dev profile supplies local ones
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class SaleProjectModulithApplicationTests {

    @Autowired
    private Environment environment;

    @Autowired
    private MockMvc mvc;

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

    /** Inventory and orders are only for logged-in users; the token check itself is covered in the auth module. */
    @Test
    void businessEndpointsRequireAnAccessToken() throws Exception {
        this.mvc.perform(get("/api/inventory/products")).andExpect(status().isUnauthorized());
        this.mvc.perform(post("/api/inventory/products").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        this.mvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
        this.mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    /** Not 401; the status itself may be 503 here because the tests have no SMTP server for the mail health check. */
    @Test
    void healthCheckIsPublic() throws Exception {
        this.mvc.perform(get("/actuator/health"))
                .andExpect(status().is(org.hamcrest.Matchers.not(401)));
    }
}
