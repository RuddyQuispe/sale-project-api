package edu.bo.uyunidev.sale.project.modulith.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Browser origins allowed to call the API, read from {@code app.security.cors.*}.
 *
 * @param allowedOrigins exact origins such as {@code https://app.example.com}; never {@code *}, because the
 *                       client sends credentials (the refresh cookie)
 */
@ConfigurationProperties("app.security.cors")
public record CorsProperties(List<String> allowedOrigins) {

    public CorsProperties {
        if (allowedOrigins == null || allowedOrigins.isEmpty() || allowedOrigins.contains("*")) {
            throw new IllegalArgumentException("app.security.cors.allowed-origins must list the exact client origins");
        }
    }
}
