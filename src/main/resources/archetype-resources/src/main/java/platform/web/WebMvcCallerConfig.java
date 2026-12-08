package ${package}.platform.web;

import ${package}.platform.security.AuthenticatedCallerResolver;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;
import java.util.Objects;

/**
 * Registers custom Spring MVC argument resolvers such as {@link CurrentCallerArgumentResolver}.
 */
@Configuration(proxyBeanMethods = false)
public class WebMvcCallerConfig implements WebMvcConfigurer {

    private final AuthenticatedCallerResolver callerResolver;

    public WebMvcCallerConfig(AuthenticatedCallerResolver callerResolver) {
        this.callerResolver = Objects.requireNonNull(callerResolver, "callerResolver must not be null");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CurrentCallerArgumentResolver(callerResolver));
    }
}
