package edu.bo.uyunidev.sale.project.modulith.security;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.web.filter.ServerHttpObservationFilter;

import io.micrometer.common.KeyValue;

/**
 * Tags the trace of an HTTP request with the session and the user behind it, so every request of one session can be
 * found in Jaeger by searching the tag {@code session.id}.
 *
 * <p>The tags are high-cardinality key values: they reach the span but never become metric dimensions.
 */
public final class SessionTracing {

    private SessionTracing() {
    }

    /**
     * @param sessionId null for access tokens issued before the {@code sid} claim existed
     */
    public static void tag(HttpServletRequest request, String userId, String sessionId) {
        ServerHttpObservationFilter.findObservationContext(request).ifPresent(trace -> {
            trace.addHighCardinalityKeyValue(KeyValue.of("user.id", userId));
            if (sessionId != null) {
                trace.addHighCardinalityKeyValue(KeyValue.of("session.id", sessionId));
            }
        });
    }
}
