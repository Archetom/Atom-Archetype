package ${package}.platform.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrustedHeaderAuthenticationFilterTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatesValidHeadersWithServerConfiguredAuthoritiesOnly() throws Exception {
        TrustedHeaderAuthenticationFilter filter =
                new TrustedHeaderAuthenticationFilter(List.of("users:read", "users:write"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(TrustedHeaderAuthenticationFilter.USER_ID_HEADER, "101");
        request.addHeader(TrustedHeaderAuthenticationFilter.TENANT_ID_HEADER, "202");
        request.addHeader("X-Admin", "true");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        AuthenticatedCallerResolver resolver = new AuthenticatedCallerResolver();
        AuthenticatedCaller caller = resolver.currentCaller().orElseThrow();
        assertEquals(101L, caller.actorId());
        assertEquals(202L, caller.tenantId());
        assertTrue(caller.hasAuthority("users:read"));
        assertEquals(2, caller.authorities().size());
    }

    @Test
    void rejectsIncompleteOrInvalidHeadersWithUnauthorized() throws Exception {
        TrustedHeaderAuthenticationFilter filter = new TrustedHeaderAuthenticationFilter(List.of("users:read"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(TrustedHeaderAuthenticationFilter.USER_ID_HEADER, "101");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
}
