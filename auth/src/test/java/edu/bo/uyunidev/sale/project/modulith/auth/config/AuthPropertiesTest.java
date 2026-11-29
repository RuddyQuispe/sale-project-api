package edu.bo.uyunidev.sale.project.modulith.auth.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AuthPropertiesTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    /** A shorter lifetime emails links that are already expired, or that the email describes as 0 minutes. */
    @ParameterizedTest
    @ValueSource(strings = {"PT0S", "-PT30M", "PT59S"})
    void resetLinkLifetimeMustBeAtLeastOneMinute(String lifetime) {
        AuthProperties properties = new AuthProperties(Duration.ofDays(7), Duration.parse(lifetime), "https://app/reset");

        assertThat(this.validator.validate(properties))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("passwordResetTokenTtl");
    }

    @ParameterizedTest
    @ValueSource(strings = {"PT1M", "PT30M"})
    void resetLinkLifetimeOfOneMinuteOrMoreIsAccepted(String lifetime) {
        AuthProperties properties = new AuthProperties(Duration.ofDays(7), Duration.parse(lifetime), "https://app/reset");

        assertThat(this.validator.validate(properties)).isEmpty();
    }
}
