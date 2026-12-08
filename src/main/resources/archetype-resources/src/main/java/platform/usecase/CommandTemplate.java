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
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Type-safe functional template for state-changing use cases.
 *
 * <p>Lifecycle:
 * <ol>
 *   <li>Verify {@link AuthenticatedCaller} and extract {@link TenantId} via {@link CallerGuard}.</li>
 *   <li>Run optional {@code prepare} outside any database transaction (e.g. password hashing).</li>
 *   <li>Execute domain mutation and persistence inside an independent {@code PROPAGATION_REQUIRES_NEW}
 *       write transaction; any thrown exception rolls back the transaction deterministically.</li>
 * </ol></p>
 */
@Component
public class CommandTemplate {

    private static final Logger log = LoggerFactory.getLogger(CommandTemplate.class);

    private final CallerGuard callerGuard;
    private final TransactionTemplate transactionTemplate;

    public CommandTemplate(CallerGuard callerGuard, PlatformTransactionManager transactionManager) {
        this.callerGuard = Objects.requireNonNull(callerGuard, "callerGuard must not be null");
        this.transactionTemplate = new TransactionTemplate(
                Objects.requireNonNull(transactionManager, "transactionManager must not be null"));
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public <R> R execute(
            OperationCode operation,
            AuthenticatedCaller caller,
            String requiredAuthority,
            Function<TenantId, R> inTransaction
    ) {
        Objects.requireNonNull(inTransaction, "inTransaction must not be null");
        return execute(operation, caller, requiredAuthority, Function.identity(),
                (tenantId, ignored) -> inTransaction.apply(tenantId));
    }

    public void executeVoid(
            OperationCode operation,
            AuthenticatedCaller caller,
            String requiredAuthority,
            Consumer<TenantId> inTransaction
    ) {
        Objects.requireNonNull(inTransaction, "inTransaction must not be null");
        execute(operation, caller, requiredAuthority, tenantId -> {
            inTransaction.accept(tenantId);
            return null;
        });
    }

    public <P> void executeVoid(
            OperationCode operation,
            AuthenticatedCaller caller,
            String requiredAuthority,
            Function<TenantId, P> prepare,
            BiConsumer<TenantId, P> inTransaction
    ) {
        Objects.requireNonNull(inTransaction, "inTransaction must not be null");
        execute(operation, caller, requiredAuthority, prepare, (tenantId, prepared) -> {
            inTransaction.accept(tenantId, prepared);
            return null;
        });
    }

    public <P, R> R execute(
            OperationCode operation,
            AuthenticatedCaller caller,
            String requiredAuthority,
            Function<TenantId, P> prepare,
            BiFunction<TenantId, P, R> inTransaction
    ) {
        Objects.requireNonNull(operation, "operation must not be null");
        Objects.requireNonNull(prepare, "prepare must not be null");
        Objects.requireNonNull(inTransaction, "inTransaction must not be null");

        boolean success = false;
        try {
            TenantId tenantId = callerGuard.requireTenant(caller, requiredAuthority);
            P prepared = prepare.apply(tenantId);
            R result = transactionTemplate.execute(status -> inTransaction.apply(tenantId, prepared));
            success = true;
            return result;
        } catch (DomainException exception) {
            log.warn("Domain command rejected: operation={}, error={}", operation.code(), exception.error());
            throw new NonRetryableAppException(
                    ErrorCode.fromDomainError(exception.error()),
                    exception.getMessage(),
                    operation.code(),
                    exception);
        } catch (NonRetryableAppException exception) {
            log.warn("Application command rejected: operation={}, error={}", operation.code(), exception.errorCode());
            throw attachOperationCode(exception, operation);
        } catch (AppException exception) {
            log.warn("Application command failed: operation={}, error={}", operation.code(), exception.errorCode());
            throw attachOperationCode(exception, operation);
        } catch (PessimisticLockingFailureException exception) {
            log.warn("Concurrent command timed out: operation={}", operation.code());
            throw new AppException(
                    ErrorCode.CONCURRENT_OPERATION,
                    ErrorCode.CONCURRENT_OPERATION.defaultMessage(),
                    operation.code(),
                    exception);
        } finally {
            log.info("Command operation completed: operation={}, success={}", operation.code(), success);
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
