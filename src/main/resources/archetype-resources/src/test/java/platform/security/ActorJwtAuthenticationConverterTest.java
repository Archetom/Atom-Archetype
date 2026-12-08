package ${package}.platform.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ActorJwtAuthenticationConverterTest {

    private final ActorJwtAuthenticationConverter converter =
            new ActorJwtAuthenticationConverter(new JwtClaimsProperties("sub", "tenant_id", "scope"));

    @Test
    void mapsValidClaimsAndSpaceSeparatedAuthorities() {
        Jwt jwt = jwt(Map.of("sub", "15", "tenant_id", 99L, "scope", "users:read users:write"));
        AbstractAuthenticationToken auth = converter.convert(jwt);

        ActorPrincipal principal = assertInstanceOf(ActorPrincipal.class, auth.getPrincipal());
        assertEquals(15L, principal.userId());
        assertEquals(99L, principal.tenantId());
        Set<String> granted = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
        assertEquals(Set.of("users:read", "users:write"), granted);
    }

    @Test
    void mapsCollectionAuthoritiesAndRejectsMissingTenant() {
        Jwt withList = jwt(Map.of("sub", "1", "tenant_id", "2", "scope", List.of("users:delete")));
        AbstractAuthenticationToken auth = converter.convert(withList);
        assertEquals(1, auth.getAuthorities().size());

        Jwt withoutTenant = jwt(Map.of("sub", "1", "scope", "users:read"));
        assertThrows(InvalidBearerTokenException.class, () -> converter.convert(withoutTenant));

        Jwt negativeActor = jwt(Map.of("sub", "-5", "tenant_id", "2"));
        assertThrows(InvalidBearerTokenException.class, () -> converter.convert(negativeActor));
    }

    private static Jwt jwt(Map<String, Object> claims) {
        return new Jwt(
                "token-value",
                Instant.now(),
                Instant.now().plusSeconds(60),
                Map.of("alg", "RS256"),
                claims);
    }
}
