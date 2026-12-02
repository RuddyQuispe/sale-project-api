package edu.bo.uyunidev.sale.project.modulith.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Access-token issuing shared with other modules. Request authorization lives in {@link WebSecurityConfiguration}.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({JwtProperties.class, CorsProperties.class, RateLimitProperties.class})
class SecurityBeansConfiguration {

    @Bean
    JwtTokenService jwtTokenService(JwtProperties properties) {
        return new JwtTokenService(jwtEncoder(properties), properties);
    }

    @Bean
    TotpService totpService() {
        return new TotpService();
    }

    static JwtEncoder jwtEncoder(JwtProperties properties) {
        return NimbusJwtEncoder.withSecretKey(properties.signingKey()).build();
    }
}
