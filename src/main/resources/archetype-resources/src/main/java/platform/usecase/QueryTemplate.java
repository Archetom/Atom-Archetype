package ${package}.platform.usecase;

import ${package}.platform.contract.AppException;
import ${package}.platform.contract.ErrorCode;
import ${package}.platform.contract.NonRetryableAppException;
import ${package}.platform.contract.OperationCode;
import ${package}.platform.domain.DomainException;
import ${package}.platform.domain.TenantId;
import ${package}.platform.security.AuthenticatedCaller;
import ${package}.platform.security.CallerGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Type-safe functional template for read-only use cases.
 *
 * <p>Validates caller authority first, optionally serves cache hits without borrowing a database
 * connection, and executes database reads inside a read-only {@code REPEATABLE_READ} snapshot.</p>
 */
@Component
public class QueryTemplate {

    private static final Logger log = LoggerFactory.getLogger(QueryTemplate.class);

    private final CallerGuard callerGuard;
    private final TransactionTemplate transactionTemplate;

    public QueryTemplate(CallerGuard callerGuard, PlatformTransactionManager transactionManager) {
        this.callerGuard = Objects.requireNonNull(callerGuard, "callerGuard must not be null");
        this.transactionTemplate = new TransactionTemplate(
                Objects.requireNonNull(transactionManager, "transactionManager must not be null"));
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.transactionTemplate.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        this.transactionTemplate.setReadOnly(true);
    }

    public <R> R execute(
            OperationCode operation,
            AuthenticatedCaller caller,
            String requiredAuthority,
            Function<TenantId, R> inTransaction
    ) {
        return executeWithCache(operation, caller, requiredAuthority, tenantId -> Optional.empty(), inTransaction);
    }

    public <R> R executeWithCache(
            OperationCode operation,
            AuthenticatedCaller caller,
            String requiredAuthority,
            Function<TenantId, Optional<R>> cacheLookup,
            Function<TenantId, R> inTransaction
    ) {
        Objects.requireNonNull(operation, "operation must not be null");
        Objects.requireNonNull(cacheLookup, "cacheLookup must not be null");
        Objects.requireNonNull(inTransaction, "inTransaction must not be null");

        boolean success = false;
        try {
            TenantId tenantId = callerGuard.requireTenant(caller, requiredAuthority);
            Optional<R> cached = Objects.requireNonNull(
                    cacheLookup.apply(tenantId), "cacheLookup must not return null");
            R result = cached.isPresent()
                    ? cached.get()
                    : transactionTemplate.execute(status -> inTransaction.apply(tenantId));
            success = true;
            return result;
        } catch (DomainException exception) {
            log.warn("Domain query rejected: operation={}, error={}", operation.code(), exception.error());
            throw new NonRetryableAppException(
                    ErrorCode.fromDomainError(exception.error()),
                    exception.getMessage(),
                    operation.code(),
                    exception);
        } catch (NonRetryableAppException exception) {
            log.warn("Application query rejected: operation={}, error={}", operation.code(), exception.errorCode());
            throw attachOperationCode(exception, operation);
        } catch (AppException exception) {
            log.warn("Application query failed: operation={}, error={}", operation.code(), exception.errorCode());
            throw attachOperationCode(exception, operation);
        } catch (PessimisticLockingFailureException exception) {
            log.warn("Concurrent query timed out: operation={}", operation.code());
            throw new AppException(
                    ErrorCode.CONCURRENT_OPERATION,
                    ErrorCode.CONCURRENT_OPERATION.defaultMessage(),
                    operation.code(),
                    exception);
        } finally {
            log.info("Query operation completed: operation={}, success={}", operation.code(), success);
        }
    }

    private static AppException attachOperationCode(AppException exception, OperationCode operation) {
        if (!ErrorCode.DEFAULT_OPERATION.equals(exception.operationCode())) {
            return exception;
        }
        if (!exception.isRetryable()) {
            return new NonRetryableAppException(
                    exception.errorCode(), exception.getMessage(), operation.code(), exception);
        }
        return new AppException(
                exception.errorCode(), exception.getMessage(), operation.code(), exception);
    }
}
