package ${package}.features.user.app;

import ${package}.features.user.domain.User;
import ${package}.features.user.domain.UserId;
import ${package}.features.user.domain.UserNotFoundException;
import ${package}.features.user.domain.UserRepository;
import ${package}.features.user.domain.UserStatus;
import ${package}.platform.cache.CacheStore;
import ${package}.platform.contract.ErrorCode;
import ${package}.platform.contract.NonRetryableAppException;
import ${package}.platform.domain.DomainEventPublisher;
import ${package}.platform.domain.PasswordHasher;
import ${package}.platform.domain.TenantId;
import ${package}.platform.security.AuthenticatedCaller;
import ${package}.platform.security.CallerGuard;
import ${package}.platform.usecase.AfterCommitExecutor;
import ${package}.platform.usecase.CommandTemplate;
import ${package}.platform.usecase.QueryTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserUseCasesTest {

    private UserRepository userRepository;
    private UserQueryRepository userQueryRepository;
    private PasswordHasher passwordHasher;
    private DomainEventPublisher eventPublisher;
    private CacheStore cacheStore;
    private UserUseCases userUseCases;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        userQueryRepository = mock(UserQueryRepository.class);
        passwordHasher = mock(PasswordHasher.class);
        eventPublisher = mock(DomainEventPublisher.class);
        cacheStore = mock(CacheStore.class);

        PlatformTransactionManager noOpTx = new PlatformTransactionManager() {
            @Override
            public TransactionStatus getTransaction(TransactionDefinition definition) {
                return new SimpleTransactionStatus();
            }

            @Override
            public void commit(TransactionStatus status) {
            }

            @Override
            public void rollback(TransactionStatus status) {
            }
        };
        CallerGuard guard = new CallerGuard();
        userUseCases = new UserUseCases(
                userRepository,
                userQueryRepository,
                passwordHasher,
                eventPublisher,
                cacheStore,
                new CommandTemplate(guard, noOpTx),
                new QueryTemplate(guard, noOpTx),
                new AfterCommitExecutor());
    }

    @Test
    void createUserRequiresWriteAuthorityAndDispatchesEvents() {
        AuthenticatedCaller readOnlyCaller = new AuthenticatedCaller(1L, 10L, Set.of(UserAuthorities.READ));
        CreateUserCommand cmd = new CreateUserCommand("alice", "alice@example.com", null, "Password123", "Alice");

        NonRetryableAppException denied = assertThrows(
                NonRetryableAppException.class,
                () -> userUseCases.createUser(readOnlyCaller, cmd));
        assertEquals(ErrorCode.ACCESS_DENIED, denied.errorCode());
        verify(userRepository, never()).save(any(), any());

        AuthenticatedCaller writer = new AuthenticatedCaller(1L, 10L, Set.of(UserAuthorities.WRITE));
        when(passwordHasher.hash("Password123")).thenReturn("bcrypt-hash");
        when(userRepository.save(eq(new TenantId(10L)), any(User.class))).thenAnswer(invocation -> {
            User arg = invocation.getArgument(1);
            arg.onPersisted(new UserId(77L), 0L, LocalDateTime.now(), LocalDateTime.now());
            return arg;
        });

        UserView created = userUseCases.createUser(writer, cmd);
        assertEquals(77L, created.id());
        assertEquals("alice", created.username());
        verify(eventPublisher).publishAll(any());
    }

    @Test
    void getUserByIdEvictsSoftDeletedCacheEntryAndReturnsNotFound() {
        AuthenticatedCaller reader = new AuthenticatedCaller(1L, 10L, Set.of(UserAuthorities.READ));
        UserView deletedCached = new UserView(
                5L, "ghost", "ghost@example.com", null, null,
                UserStatus.DELETED.code(), UserStatus.DELETED.displayName(), false,
                null, false, false, LocalDateTime.now(), LocalDateTime.now());

        when(cacheStore.get(new TenantId(10L), "users", "5", UserView.class))
                .thenReturn(Optional.of(deletedCached));

        NonRetryableAppException notFound = assertThrows(
                NonRetryableAppException.class,
                () -> userUseCases.getUserById(reader, 5L));
        assertEquals(ErrorCode.RESOURCE_NOT_FOUND, notFound.errorCode());
        verify(cacheStore).evict(new TenantId(10L), "users", "5");
        verify(userQueryRepository, never()).findVisibleById(any(), any());
    }
}
