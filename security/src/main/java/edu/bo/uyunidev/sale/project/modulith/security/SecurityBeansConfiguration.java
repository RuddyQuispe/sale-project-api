package edu.bo.uyunidev.sale.project.modulith.security;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Security building blocks shared with other modules: password hashing and access-token issuing.
 * Request authorization rules are intentionally not configured yet.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtProperties.class)
class SecurityBeansConfiguration {

    @Bean
    PasswordEncoder passwordEncoder() {
        // Stores hashes as "{bcrypt}..." so the algorithm can be upgraded later without breaking existing users
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    JwtTokenService jwtTokenService(JwtProperties properties) {
        return new JwtTokenService(jwtEncoder(properties), properties, Clock.systemUTC());
    }

    static JwtEncoder jwtEncoder(JwtProperties properties) {
        return NimbusJwtEncoder.withSecretKey(properties.signingKey()).build();
    }
}
