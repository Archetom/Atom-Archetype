package ${package}.platform.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Resolves the verified {@link AuthenticatedCaller} from Spring Security's current context.
 */
@Component
public class AuthenticatedCallerResolver {

    public Optional<AuthenticatedCaller> currentCaller() {
        return from(SecurityContextHolder.getContext().getAuthentication());
    }

    public Optional<AuthenticatedCaller> from(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof ActorPrincipal principal)) {
            return Optional.empty();
        }
        return Optional.of(new AuthenticatedCaller(
                principal.userId(),
                principal.tenantId(),
                authentication.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .collect(Collectors.toUnmodifiableSet())));
    }
}
