package ${package}.platform.usecase;

import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;

import java.util.Map;

/**
 * Propagates SLF4J MDC context (such as {@code requestId}) to {@code @Async} event handlers
 * and restores the worker thread's previous context afterwards.
 */
@Configuration(proxyBeanMethods = false)
@EnableAsync
public class AsyncTaskConfig {

    @Bean
    public TaskDecorator loggingContextTaskDecorator() {
        return AsyncTaskConfig::propagateLoggingContext;
    }

    public static Runnable propagateLoggingContext(Runnable task) {
        Map<String, String> submitterContext = MDC.getCopyOfContextMap();
        return () -> {
            Map<String, String> workerContext = MDC.getCopyOfContextMap();
            replaceLoggingContext(submitterContext);
            try {
                task.run();
            } finally {
                replaceLoggingContext(workerContext);
            }
        };
    }

    private static void replaceLoggingContext(Map<String, String> context) {
        if (context == null) {
            MDC.clear();
        } else {
            MDC.setContextMap(context);
        }
    }
}
