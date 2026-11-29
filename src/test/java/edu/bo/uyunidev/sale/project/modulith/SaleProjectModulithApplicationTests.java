package edu.bo.uyunidev.sale.project.modulith;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

// Main config has no secrets on purpose; the dev profile supplies local ones
@SpringBootTest
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class SaleProjectModulithApplicationTests {

    @Test
    void contextLoads() {
    }
}
