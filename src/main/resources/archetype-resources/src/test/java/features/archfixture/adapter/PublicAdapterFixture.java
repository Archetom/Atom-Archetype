package ${package}.features.archfixture.adapter;

import ${package}.features.archfixture.domain.DomainRuleFixtures;
import ${package}.platform.persistence.TenantJdbcSupport;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public adapter fixture in {@code target/test-classes} used to verify adapter visibility,
 * controller boundary, raw JDBC, and TenantId rules.
 */
public class PublicAdapterFixture {

    @RestController
    static class BypassingController {
        DomainRuleFixtures.ScopedRepository repository;
    }

    static class RawJdbcAdapter {
        JdbcClient rawJdbcClient;
    }

    @Repository
    static class UnscopedJdbcRepository {
        TenantJdbcSupport tenantJdbc;

        Object findAllWithoutTenant() {
            return tenantJdbc;
        }
    }
}
