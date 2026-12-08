package ${package}.platform.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Maps a verified bearer JWT to an {@link ActorPrincipal}.
 *
 * <p>Both actor and tenant claims must contain positive numeric IDs; a valid signature alone
 * never grants access without verified identity and tenant claims.</p>
 */
public class ActorJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final JwtClaimsProperties properties;

    public ActorJwtAuthenticationConverter(JwtClaimsProperties properties) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        ActorPrincipal principal = new ActorPrincipal(
                positiveId(jwt, properties.userIdClaim()),
                positiveId(jwt, properties.tenantClaim()));
        return UsernamePasswordAuthenticationToken.authenticated(principal, null, authorities(jwt));
    }

    private static long positiveId(Jwt jwt, String claim) {
        Object value = jwt.getClaims().get(claim);
        if (value != null) {
            try {
                long id = Long.parseLong(value.toString());
                if (id > 0) {
                    return id;
                }
            } catch (NumberFormatException ignored) {
                // Rejected below without echoing sensitive claim content.
            }
        }
        throw new InvalidBearerTokenException("Token claim " + claim + " must be a positive ID");
    }

    private List<GrantedAuthority> authorities(Jwt jwt) {
        Stream<String> names = switch (jwt.getClaims().get(properties.authoritiesClaim())) {
            case String text -> Arrays.stream(text.split("\\s+"));
            case Collection<?> values -> values.stream().map(String::valueOf);
            case null, default -> Stream.empty();
        };
        return names.map(String::trim)
                .filter(name -> !name.isEmpty())
                .distinct()
                .map(SimpleGrantedAuthority::new)
                .map(GrantedAuthority.class::cast)
                .toList();
    }
}
