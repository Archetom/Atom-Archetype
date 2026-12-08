package ${package}.platform.web;

import ${package}.platform.security.AuthenticatedCaller;
import ${package}.platform.security.AuthenticatedCallerResolver;
import ${package}.platform.security.CurrentCaller;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.Objects;

/**
 * Resolves {@code @CurrentCaller AuthenticatedCaller} controller parameters directly from
 * Spring Security's verified principal, never from client request fields.
 */
public class CurrentCallerArgumentResolver implements HandlerMethodArgumentResolver {

    private final AuthenticatedCallerResolver callerResolver;

    public CurrentCallerArgumentResolver(AuthenticatedCallerResolver callerResolver) {
        this.callerResolver = Objects.requireNonNull(callerResolver, "callerResolver must not be null");
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentCaller.class)
                && AuthenticatedCaller.class.isAssignableFrom(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest,
            WebDataBinderFactory binderFactory
    ) {
        return callerResolver.currentCaller().orElse(null);
    }
}
