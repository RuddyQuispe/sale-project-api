package edu.bo.uyunidev.sale.project.modulith.security;

import java.time.Duration;
import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtAudienceValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtTypeValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * Request authorization: every request needs a valid access token, except the auth endpoints that start a session
 * or recover an account. Any authenticated user may call every endpoint (no roles).
 */
@Configuration(proxyBeanMethods = false)
class WebSecurityConfiguration {

    @Bean
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, RateLimitProperties rateLimit) throws Exception {
        http
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh", "/api/auth/logout", "/api/auth/forgot-password",
                                "/api/auth/verify-reset-token", "/api/auth/reset-password").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        // Spring forwards unhandled errors here; protecting it would turn every error into a 401
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated())
                // Uses the CorsConfigurationSource bean; it runs before authentication, so a preflight needs no token
                .cors(Customizer.withDefaults())
                // After CORS, so a 429 still carries the headers the browser needs to show it to the Angular client.
                // Created here, not as a bean, so Boot does not also register it as a plain servlet filter
                .addFilterAfter(new RateLimitFilter(rateLimit), CorsFilter.class)
                .oauth2ResourceServer(resourceServer -> resourceServer.jwt(Customizer.withDefaults()))
                // No server session: each request is authenticated by its own token
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // CSRF needs a credential the browser sends by itself. The access token travels in a header, and the
                // refresh cookie is SameSite=Strict and limited to /api/auth, so cross-site requests never carry it
                .csrf(AbstractHttpConfigurer::disable);
        return http.build();
    }

    /** The Angular client runs on another origin; it sends the refresh cookie, so origins are listed exactly. */
    @Bean
    CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.allowedOrigins());
        cors.setAllowedMethods(List.of(HttpMethod.GET.name(), HttpMethod.POST.name()));
        cors.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));
        cors.setAllowCredentials(true);
        // The browser caches the preflight answer instead of repeating it before every request
        cors.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }

    /** Same HS256 key that signs the tokens (JwtTokenService). */
    @Bean
    JwtDecoder jwtDecoder(JwtProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(properties.signingKey())
                .macAlgorithm(MacAlgorithm.HS256)
                // The typ header is checked by JwtTypeValidator below, which accepts "at+jwt"
                .validateType(false)
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                new JwtIssuerValidator(properties.issuer()),
                new JwtAudienceValidator(properties.audience()),
                // RFC 9068: only access tokens, never another kind of JWT signed with the same key
                new JwtTypeValidator("at+jwt", "application/at+jwt")));
        return decoder;
    }
}
