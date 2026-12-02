package edu.bo.uyunidev.sale.project.modulith.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;

import org.junit.jupiter.api.Test;

class CorsPropertiesTest {

    /** Startup fails instead of running with no client origin or with every origin. */
    @Test
    void missingEmptyOrWildcardOriginsAreRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> new CorsProperties(null));
        assertThatIllegalArgumentException().isThrownBy(() -> new CorsProperties(List.of()));
        assertThatIllegalArgumentException().isThrownBy(() -> new CorsProperties(List.of("http://localhost:4200", "*")));
    }

    @Test
    void exactOriginsAreAccepted() {
        assertThat(new CorsProperties(List.of("http://localhost:4200")).allowedOrigins()).containsExactly("http://localhost:4200");
    }
}
