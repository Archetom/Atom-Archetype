package ${package}.features.archfixture.domain;

import ${package}.platform.domain.AggregateRoot;
import ${package}.platform.domain.TenantId;

import java.net.http.HttpClient;
import java.sql.Connection;

/**
 * Test-only fixtures located in {@code target/test-classes} to verify negative domain rules.
 */
public final class DomainRuleFixtures {

    private DomainRuleFixtures() {
    }

    public static class HttpInDomain {
        HttpClient client;
    }

    public static class SqlInDomain {
        Connection connection;
    }

    public static class ThreadLocalInDomain {
        final ThreadLocal<String> context = new ThreadLocal<>();
    }

    public static class MutableSetterAggregate extends AggregateRoot<Long> {
        private Long id;
        private String state;

        @Override
        public Long getId() {
            return id;
        }

        public void setState(String state) {
            this.state = state;
        }
    }

    public static class CleanBusinessAggregate extends AggregateRoot<Long> {
        private Long id;
        private String state;

        @Override
        public Long getId() {
            return id;
        }

        public void transitionTo(String next) {
            this.state = next;
        }
    }

    public interface UnscopedRepository {
        Object findByEmail(String email);
    }

    public interface ScopedRepository {
        Object findByEmail(TenantId tenantId, String email);
    }
}
