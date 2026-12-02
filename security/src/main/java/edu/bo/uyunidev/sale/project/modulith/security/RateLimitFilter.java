package edu.bo.uyunidev.sale.project.modulith.security;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.ConcurrentMap;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;

import lombok.extern.slf4j.Slf4j;

/**
 * Fixed-window limit per client address and endpoint on the public auth endpoints where an attacker can guess a
 * password, a code or a reset link, or flood mailboxes. Counters live in memory, so they are per instance.
 */
@Slf4j
class RateLimitFilter extends OncePerRequestFilter {

    // Refresh is left out: its token is 256 random bits, and a shared address (office NAT, proxy) would log users out
    private static final Set<String> LIMITED_PATHS = Set.of("/api/auth/login", "/api/auth/forgot-password",
            "/api/auth/verify-reset-token", "/api/auth/reset-password");

    private final RateLimitProperties properties;
    private final ConcurrentMap<String, RateLimitWindow> windows;

    RateLimitFilter(RateLimitProperties properties) {
        this.properties = properties;
        // Each window removes itself when it ends, and the size cap bounds memory when an attacker rotates addresses
        this.windows = Caffeine.newBuilder()
                .maximumSize(100_000)
                .expireAfter(Expiry.<String, RateLimitWindow>creating((key, window) -> Duration.between(Instant.now(), window.end())))
                .<String, RateLimitWindow>build()
                .asMap();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !HttpMethod.POST.matches(request.getMethod()) || !LIMITED_PATHS.contains(this.pathOf(request));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Instant now = Instant.now();
        // Behind a proxy every client shares the proxy address; trusting X-Forwarded-For depends on the deployment
        String key = request.getRemoteAddr() + " " + this.pathOf(request);
        // compute() runs atomically per key, so simultaneous attempts of one client are all counted
        RateLimitWindow window = this.windows.compute(key, (ignored, current) -> current == null || !now.isBefore(current.end())
                ? new RateLimitWindow(now.plus(this.properties.window()), 1)
                : new RateLimitWindow(current.end(), current.attempts() + 1));

        if (window.attempts() <= this.properties.requests()) {
            chain.doFilter(request, response);
            return;
        }
        // Logged once per window, so an attack is visible without one line per refused request
        if (window.attempts() == this.properties.requests() + 1) {
            log.warn("Rate limit reached for {} on {}", request.getRemoteAddr(), this.pathOf(request));
        }
        // Rounded up: a client that waits exactly this long finds the window already open
        long retryAfterSeconds = Math.max(1, (Duration.between(now, window.end()).toMillis() + 999) / 1000);
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        // Same RFC 9457 shape and stable code as the other API errors
        response.getWriter().write("""
                {"type":"about:blank","title":"Too Many Requests","status":429,\
                "detail":"Too many attempts, try again later","code":"AUTH_RATE_LIMITED"}""");
    }

    private String pathOf(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }
}
