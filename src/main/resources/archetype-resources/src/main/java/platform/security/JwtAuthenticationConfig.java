package ${package}.platform.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers JWT claim mapping configuration for the HTTP resource server.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtClaimsProperties.class)
public class JwtAuthenticationConfig {

    @Bean
    public ActorJwtAuthenticationConverter actorJwtAuthenticationConverter(JwtClaimsProperties properties) {
        return new ActorJwtAuthenticationConverter(properties);
    }
}
