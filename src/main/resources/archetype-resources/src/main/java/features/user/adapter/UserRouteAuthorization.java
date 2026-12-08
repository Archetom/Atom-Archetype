package ${package}.features.user.adapter;

import ${package}.features.user.app.UserAuthorities;
import ${package}.platform.security.ApiRouteAuthorization;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.stereotype.Component;

/**
 * Declares HTTP route authority requirements for {@code /api/v1/users/**}.
 */
@Component
class UserRouteAuthorization implements ApiRouteAuthorization {

    @Override
    public void authorize(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry authorize
    ) {
        authorize
                .requestMatchers(HttpMethod.GET, "/api/v1/users", "/api/v1/users/**")
                .hasAuthority(UserAuthorities.READ)
                .requestMatchers(HttpMethod.POST, "/api/v1/users", "/api/v1/users/**")
                .hasAuthority(UserAuthorities.WRITE)
                .requestMatchers(HttpMethod.PUT, "/api/v1/users/**")
                .hasAuthority(UserAuthorities.WRITE)
                .requestMatchers(HttpMethod.DELETE, "/api/v1/users/**")
                .hasAuthority(UserAuthorities.DELETE);
    }
}
