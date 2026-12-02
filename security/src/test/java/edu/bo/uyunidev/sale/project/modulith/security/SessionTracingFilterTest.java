package edu.bo.uyunidev.sale.project.modulith.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.observation.ServerRequestObservationContext;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.ServerHttpObservationFilter;

import io.micrometer.common.KeyValue;

class SessionTracingFilterTest {

    private final SessionTracingFilter filter = new SessionTracingFilter();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void tagsTheRequestTraceWithTheSessionAndUserOfTheAccessToken() throws Exception {
        authenticate(Jwt.withTokenValue("token").header("alg", "HS256").subject("42").claim("sid", "session-1").build());
        MockHttpServletRequest request = new MockHttpServletRequest();
        ServerRequestObservationContext trace = traceOf(request);
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(trace.getHighCardinalityKeyValues())
                .containsExactlyInAnyOrder(KeyValue.of("session.id", "session-1"), KeyValue.of("user.id", "42"));
        assertThat(chain.getRequest()).isSameAs(request);
    }

    /** Tokens issued before the sid claim existed stay valid until they expire. */
    @Test
    void tagsOnlyTheUserWhenTheTokenHasNoSession() throws Exception {
        authenticate(Jwt.withTokenValue("token").header("alg", "HS256").subject("42").build());
        MockHttpServletRequest request = new MockHttpServletRequest();
        ServerRequestObservationContext trace = traceOf(request);

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(trace.getHighCardinalityKeyValues()).containsExactly(KeyValue.of("user.id", "42"));
    }

    @Test
    void leavesAnonymousRequestsUntagged() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        ServerRequestObservationContext trace = traceOf(request);
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(trace.getHighCardinalityKeyValues()).isEmpty();
        assertThat(chain.getRequest()).isSameAs(request);
    }

    private static void authenticate(Jwt jwt) {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    /** Stands in for ServerHttpObservationFilter, which stores the context of the request span in this attribute. */
    private static ServerRequestObservationContext traceOf(MockHttpServletRequest request) {
        ServerRequestObservationContext trace = new ServerRequestObservationContext(request, new MockHttpServletResponse());
        request.setAttribute(ServerHttpObservationFilter.CURRENT_OBSERVATION_CONTEXT_ATTRIBUTE, trace);
        return trace;
    }
}
