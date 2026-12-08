package ${package}.platform.usecase;

import ${package}.platform.contract.ErrorCode;
import ${package}.platform.contract.NonRetryableAppException;
import ${package}.platform.contract.OperationCode;
import ${package}.platform.domain.DomainError;
import ${package}.platform.domain.DomainException;
import ${package}.platform.security.AuthenticatedCaller;
import ${package}.platform.security.CallerGuard;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TemplatesAndAfterCommitTest {

    private static final OperationCode TEST_OP = new OperationCode() {
        @Override
        public String code() {
            return "9001";
        }

        @Override
        public String description() {
            return "test op";
        }
    };

    @Test
    void commandTemplateRunsPrepareOutsideTransactionAndRollsBackOnDomainFailure() {
        AtomicBoolean txActiveDuringPrepare = new AtomicBoolean(true);
        AtomicBoolean rolledBack = new AtomicBoolean(false);

        PlatformTransactionManager txManager = new RecordingTransactionManager(rolledBack);
        CommandTemplate template = new CommandTemplate(new CallerGuard(), txManager);
        AuthenticatedCaller caller = new AuthenticatedCaller(1L, 9L, Set.of("items:write"));

        NonRetryableAppException ex = assertThrows(
                NonRetryableAppException.class,
                () -> template.execute(
                        TEST_OP,
                        caller,
                        "items:write",
                        tenantId -> {
                            txActiveDuringPrepare.set(TransactionSynchronizationManager.isActualTransactionActive());
                            return "prepared-" + tenantId.value();
                        },
                        (tenantId, prepared) -> {
                            assertEquals("prepared-9", prepared);
                            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
                            throw new DomainException(DomainError.RULE_VIOLATION, "rejected transition");
                        }));

        assertFalse(txActiveDuringPrepare.get());
        assertTrue(rolledBack.get());
        assertEquals(ErrorCode.DOMAIN_RULE_VIOLATION, ex.errorCode());
        assertEquals("9001", ex.operationCode());
    }

    @Test
    void queryTemplateServesCacheHitsWithoutOpeningDatabaseTransaction() {
        AtomicInteger txCount = new AtomicInteger();
        PlatformTransactionManager txManager = new CountingTransactionManager(txCount);
        QueryTemplate template = new QueryTemplate(new CallerGuard(), txManager);
        AuthenticatedCaller caller = new AuthenticatedCaller(1L, 9L, Set.of("items:read"));

        String value = template.executeWithCache(
                TEST_OP,
                caller,
                "items:read",
                tenantId -> Optional.of("cached-" + tenantId.value()),
                tenantId -> "db-" + tenantId.value());

        assertEquals("cached-9", value);
        assertEquals(0, txCount.get());
    }

    @Test
    void afterCommitExecutorIsolatesIndependentCallbacks() {
        AfterCommitExecutor executor = new AfterCommitExecutor();
        List<String> executed = new ArrayList<>();

        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        try {
            executor.execute(() -> {
                executed.add("first");
                throw new RuntimeException("boom");
            });
            executor.execute(() -> executed.add("second"));

            assertTrue(executed.isEmpty(), "Callbacks must wait until commit");
            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCommit();
            }
        } finally {
            TransactionSynchronizationManager.setActualTransactionActive(false);
            TransactionSynchronizationManager.clearSynchronization();
        }

        assertEquals(List.of("first", "second"), executed);
    }

    private static final class RecordingTransactionManager implements PlatformTransactionManager {
        private final AtomicBoolean rolledBack;

        private RecordingTransactionManager(AtomicBoolean rolledBack) {
            this.rolledBack = rolledBack;
        }

        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            TransactionSynchronizationManager.setActualTransactionActive(true);
            TransactionSynchronizationManager.initSynchronization();
            return new SimpleTransactionStatus();
        }

        @Override
        public void commit(TransactionStatus status) {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }

        @Override
        public void rollback(TransactionStatus status) {
            rolledBack.set(true);
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }

    private static final class CountingTransactionManager implements PlatformTransactionManager {
        private final AtomicInteger count;

        private CountingTransactionManager(AtomicInteger count) {
            this.count = count;
        }

        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            count.incrementAndGet();
            return new SimpleTransactionStatus();
        }

        @Override
        public void commit(TransactionStatus status) {
        }

        @Override
        public void rollback(TransactionStatus status) {
        }
    }
}
