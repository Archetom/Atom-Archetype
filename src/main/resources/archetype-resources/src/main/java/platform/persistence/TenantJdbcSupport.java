package ${package}.platform.persistence;

import ${package}.platform.domain.AggregateVersionConflictException;
import ${package}.platform.domain.TenantId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Objects;

/**
 * Fail-closed tenant-scoped {@link JdbcClient} gateway for feature persistence adapters.
 *
 * <p>Every statement requires a non-null {@link TenantId} and binds {@code :tenantId} up front,
 * making unscoped SQL structurally difficult and detectable by {@code ArchitectureBoundaryTest}.</p>
 */
@Component
public class TenantJdbcSupport {

    private final JdbcClient jdbcClient;

    public TenantJdbcSupport(JdbcClient jdbcClient) {
        this.jdbcClient = Objects.requireNonNull(jdbcClient, "jdbcClient must not be null");
    }

    /**
     * Begins a named-parameter SQL statement pre-bound with {@code :tenantId}.
     */
    public JdbcClient.StatementSpec sql(TenantId tenantId, String sql) {
        requireTenant(tenantId);
        if (sql == null || sql.isBlank()) {
            throw new IllegalArgumentException("sql must not be blank");
        }
        return jdbcClient.sql(sql).param("tenantId", tenantId.value());
    }

    /**
     * Executes an {@code INSERT} statement and returns its generated positive primary key.
     */
    public long insertAndReturnId(TenantId tenantId, JdbcClient.StatementSpec statement) {
        requireTenant(tenantId);
        Objects.requireNonNull(statement, "statement must not be null");
        KeyHolder keyHolder = new GeneratedKeyHolder();
        int affected = statement.update(keyHolder);
        if (affected != 1) {
            throw new IllegalStateException("Insert did not affect exactly one row: affected=" + affected);
        }
        Number key = keyHolder.getKey();
        if (key == null || key.longValue() <= 0) {
            throw new IllegalStateException("Insert did not return a positive generated key");
        }
        return key.longValue();
    }

    /**
     * Executes a version-guarded {@code UPDATE} and raises {@link AggregateVersionConflictException}
     * when zero rows match (concurrent update or deleted/mismatched record).
     */
    public void updateWithOptimisticLock(TenantId tenantId, JdbcClient.StatementSpec statement) {
        requireTenant(tenantId);
        Objects.requireNonNull(statement, "statement must not be null");
        int affected = statement.update();
        if (affected != 1) {
            throw new AggregateVersionConflictException();
        }
    }

    public static void requireTenant(TenantId tenantId) {
        if (tenantId == null) {
            throw new IllegalArgumentException("TenantId is required for every persistence operation");
        }
    }

    /**
     * Checks whether a {@link DuplicateKeyException} or its root cause cites a named unique constraint.
     */
    public static boolean isConstraintViolation(DuplicateKeyException exception, String constraintName) {
        if (exception == null || constraintName == null || constraintName.isBlank()) {
            return false;
        }
        String needle = constraintName.toLowerCase(Locale.ROOT);
        for (Throwable cursor = exception; cursor != null; cursor = cursor.getCause()) {
            String message = cursor.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains(needle)) {
                return true;
            }
        }
        return false;
    }
}
