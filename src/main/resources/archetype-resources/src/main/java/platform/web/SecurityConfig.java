package ${package}.platform.web;

import ${package}.platform.security.ActorJwtAuthenticationConverter;
import ${package}.platform.security.ApiRouteAuthorization;
import ${package}.platform.security.TrustedHeaderAuthenticationFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

import java.util.Arrays;
import java.util.List;

/**
 * Fail-closed stateless HTTP security configuration.
 *
 * <p>Authenticates bearer JWTs whenever a {@link JwtDecoder} is configured. The trusted-header
 * adapter is restricted to {@code (dev | test) & !prod} when explicitly enabled. Without any
 * authentication adapter, business endpoints reject every request with HTTP 401.</p>
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);
    private static final String TRUSTED_HEADER_AUTHORITIES = "atom.security.trusted-header.authorities";

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            ObjectProvider<TrustedHeaderAuthenticationFilter> trustedHeaderFilter,
            ObjectProvider<JwtDecoder> jwtDecoder,
            ObjectProvider<ActorJwtAuthenticationConverter> jwtAuthenticationConverter,
            ObjectProvider<ApiRouteAuthorization> routeAuthorizations
    ) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exceptions ->
                        exceptions.authenticationEntryPoint(unauthorizedEntryPoint()))
                .authorizeHttpRequests(authorize -> {
                    authorize.requestMatchers(
                            "/actuator/health",
                            "/actuator/health/**",
                            "/api/health",
                            "/swagger-ui.html",
                            "/swagger-ui/**",
                            "/v3/api-docs",
                            "/v3/api-docs/**",
                            "/v3/api-docs.yaml"
                    ).permitAll();
                    routeAuthorizations.orderedStream().forEach(routes -> routes.authorize(authorize));
                    authorize.requestMatchers("/api/**").authenticated()
                            .anyRequest().denyAll();
                });

        JwtDecoder decoder = jwtDecoder.getIfAvailable();
        if (decoder != null) {
            http.oauth2ResourceServer(resourceServer -> resourceServer.jwt(jwt -> jwt
                    .decoder(decoder)
                    .jwtAuthenticationConverter(jwtAuthenticationConverter.getObject())));
        }

        TrustedHeaderAuthenticationFilter filter = trustedHeaderFilter.getIfAvailable();
        if (filter != null) {
            http.addFilterBefore(filter, AnonymousAuthenticationFilter.class);
        }

        if (decoder == null && filter == null) {
            log.warn("No request authentication is configured; every /api/** request is rejected with HTTP 401. "
                    + "Configure spring.security.oauth2.resourceserver.jwt.issuer-uri for production.");
        }
        return http.build();
    }

    @Bean
    public AuthenticationEntryPoint unauthorizedEntryPoint() {
        return new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);
    }

    @Bean
    @Profile("(dev | test) & !prod")
    @ConditionalOnProperty(
            prefix = "atom.security.trusted-header",
            name = "enabled",
            havingValue = "true"
    )
    public TrustedHeaderAuthenticationFilter trustedHeaderAuthenticationFilter(Environment environment) {
        return new TrustedHeaderAuthenticationFilter(configuredAuthorities(environment));
    }

    @Bean
    @Profile("(dev | test) & !prod")
    @ConditionalOnProperty(
            prefix = "atom.security.trusted-header",
            name = "enabled",
            havingValue = "true"
    )
    public FilterRegistrationBean<TrustedHeaderAuthenticationFilter> trustedHeaderFilterRegistration(
            TrustedHeaderAuthenticationFilter filter
    ) {
        FilterRegistrationBean<TrustedHeaderAuthenticationFilter> registration =
                new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    private static List<String> configuredAuthorities(Environment environment) {
        String value = environment.getProperty(TRUSTED_HEADER_AUTHORITIES, "");
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(authority -> !authority.isEmpty())
                .distinct()
                .toList();
    }
}
