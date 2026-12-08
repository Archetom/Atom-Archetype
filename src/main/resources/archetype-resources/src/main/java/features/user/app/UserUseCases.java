package ${package}.features.user.app;

import ${package}.features.user.domain.Email;
import ${package}.features.user.domain.PasswordHash;
import ${package}.features.user.domain.PasswordPolicy;
import ${package}.features.user.domain.PhoneNumber;
import ${package}.features.user.domain.User;
import ${package}.features.user.domain.UserId;
import ${package}.features.user.domain.UserNotFoundException;
import ${package}.features.user.domain.UserRepository;
import ${package}.features.user.domain.UserStatus;
import ${package}.features.user.domain.Username;
import ${package}.platform.cache.CacheStore;
import ${package}.platform.contract.ErrorCode;
import ${package}.platform.contract.NonRetryableAppException;
import ${package}.platform.contract.PageResult;
import ${package}.platform.domain.DomainEvent;
import ${package}.platform.domain.DomainEventPublisher;
import ${package}.platform.domain.InvalidValueException;
import ${package}.platform.domain.PasswordHasher;
import ${package}.platform.domain.TenantId;
import ${package}.platform.security.AuthenticatedCaller;
import ${package}.platform.usecase.AfterCommitExecutor;
import ${package}.platform.usecase.CommandTemplate;
import ${package}.platform.usecase.QueryTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Application use cases for the tenant-scoped User vertical slice.
 */
@Service
public class UserUseCases {

    private static final Logger log = LoggerFactory.getLogger(UserUseCases.class);
    private static final String CACHE_NAMESPACE = "users";
    private static final Duration CACHE_TTL = Duration.ofMinutes(15);

    private final UserRepository userRepository;
    private final UserQueryRepository userQueryRepository;
    private final PasswordHasher passwordHasher;
    private final DomainEventPublisher eventPublisher;
    private final CacheStore cacheStore;
    private final CommandTemplate commandTemplate;
    private final QueryTemplate queryTemplate;
    private final AfterCommitExecutor afterCommitExecutor;

    public UserUseCases(
            UserRepository userRepository,
            UserQueryRepository userQueryRepository,
            PasswordHasher passwordHasher,
            DomainEventPublisher eventPublisher,
            CacheStore cacheStore,
            CommandTemplate commandTemplate,
            QueryTemplate queryTemplate,
            AfterCommitExecutor afterCommitExecutor
    ) {
        this.userRepository = Objects.requireNonNull(userRepository);
        this.userQueryRepository = Objects.requireNonNull(userQueryRepository);
        this.passwordHasher = Objects.requireNonNull(passwordHasher);
        this.eventPublisher = Objects.requireNonNull(eventPublisher);
        this.cacheStore = Objects.requireNonNull(cacheStore);
        this.commandTemplate = Objects.requireNonNull(commandTemplate);
        this.queryTemplate = Objects.requireNonNull(queryTemplate);
        this.afterCommitExecutor = Objects.requireNonNull(afterCommitExecutor);
    }

    public UserView createUser(AuthenticatedCaller caller, CreateUserCommand command) {
        return commandTemplate.execute(
                UserOperation.USER_CREATE,
                caller,
                UserAuthorities.WRITE,
                tenantId -> prepareNewUser(tenantId, command),
                (tenantId, user) -> {
                    User saved = userRepository.save(tenantId, user);
                    List<DomainEvent> events = saved.pullDomainEvents();
                    UserView view = UserView.from(saved);
                    String cacheKey = cacheKey(saved.getId());
                    afterCommitExecutor.execute(() -> eventPublisher.publishAll(events));
                    afterCommitExecutor.execute(() -> cacheStore.put(tenantId, CACHE_NAMESPACE, cacheKey, view, CACHE_TTL));
                    log.info("User created: userId={}, tenantId={}", saved.getId().value(), tenantId.value());
                    return view;
                });
    }

    public UserView getUserById(AuthenticatedCaller caller, Long rawUserId) {
        return queryTemplate.executeWithCache(
                UserOperation.USER_GET,
                caller,
                UserAuthorities.READ,
                tenantId -> {
                    UserId id = UserId.of(rawUserId);
                    return lookupCachedVisibleUser(tenantId, id);
                },
                tenantId -> {
                    UserId id = UserId.of(rawUserId);
                    UserView view = userQueryRepository.findVisibleById(tenantId, id)
                            .orElseThrow(UserNotFoundException::new);
                    cacheStore.put(tenantId, CACHE_NAMESPACE, cacheKey(id), view, CACHE_TTL);
                    return view;
                });
    }

    public PageResult<UserView> queryUsers(AuthenticatedCaller caller, UserQuery query) {
        return queryTemplate.execute(
                UserOperation.USER_QUERY,
                caller,
                UserAuthorities.READ,
                tenantId -> {
                    if (query == null) {
                        throw new NonRetryableAppException(
                                ErrorCode.PARAMETER_INVALID, "Query parameters must not be empty");
                    }
                    int page = query.page();
                    int size = query.size();
                    if (page < 1 || size < 1 || size > UserQuery.MAX_SIZE) {
                        throw new NonRetryableAppException(
                                ErrorCode.PARAMETER_INVALID, "Page number must be >= 1 and size between 1 and 100");
                    }
                    UserStatus statusFilter = parseQueryStatus(query.status());
                    return userQueryRepository.queryVisibleUsers(
                            tenantId, query.username(), query.email(), statusFilter, page, size);
                });
    }

    public void updateUserStatus(AuthenticatedCaller caller, Long rawUserId, String targetStatusCode) {
        commandTemplate.executeVoid(
                UserOperation.USER_UPDATE_STATUS,
                caller,
                UserAuthorities.WRITE,
                tenantId -> {
                    UserId id = UserId.of(rawUserId);
                    UserStatus targetStatus = UserStatus.fromCode(targetStatusCode);
                    User user = loadVisibleAggregate(tenantId, id);
                    user.changeStatus(targetStatus, "status update");
                    User saved = userRepository.save(tenantId, user);
                    List<DomainEvent> events = saved.pullDomainEvents();
                    afterCommitExecutor.execute(() -> eventPublisher.publishAll(events));
                    afterCommitExecutor.execute(() -> cacheStore.evict(tenantId, CACHE_NAMESPACE, cacheKey(id)));
                    log.info("User status updated: userId={}, tenantId={}, status={}",
                            id.value(), tenantId.value(), targetStatus.code());
                });
    }

    public void deleteUser(AuthenticatedCaller caller, Long rawUserId) {
        commandTemplate.executeVoid(
                UserOperation.USER_DELETE,
                caller,
                UserAuthorities.DELETE,
                tenantId -> {
                    UserId id = UserId.of(rawUserId);
                    User user = loadVisibleAggregate(tenantId, id);
                    user.delete();
                    User saved = userRepository.save(tenantId, user);
                    List<DomainEvent> events = saved.pullDomainEvents();
                    afterCommitExecutor.execute(() -> eventPublisher.publishAll(events));
                    afterCommitExecutor.execute(() -> cacheStore.evict(tenantId, CACHE_NAMESPACE, cacheKey(id)));
                    log.info("User soft-deleted: userId={}, tenantId={}", id.value(), tenantId.value());
                });
    }

    private User prepareNewUser(TenantId tenantId, CreateUserCommand command) {
        if (command == null) {
            throw new NonRetryableAppException(
                    ErrorCode.PARAMETER_INVALID, "Request parameters must not be empty");
        }
        Username username = new Username(command.username());
        Email email = new Email(command.email());
        PhoneNumber phone = (command.phoneNumber() == null || command.phoneNumber().isBlank())
                ? null : new PhoneNumber(command.phoneNumber());
        PasswordPolicy.validate(command.password());
        PasswordHash passwordHash = PasswordHash.fromTrustedHash(passwordHasher.hash(command.password()));
        return User.create(tenantId, username, email, phone, passwordHash, command.realName());
    }

    private Optional<UserView> lookupCachedVisibleUser(TenantId tenantId, UserId id) {
        Optional<UserView> cached = cacheStore.get(tenantId, CACHE_NAMESPACE, cacheKey(id), UserView.class);
        if (cached.isEmpty()) {
            return Optional.empty();
        }
        if (UserStatus.DELETED.code().equals(cached.get().status())) {
            cacheStore.evict(tenantId, CACHE_NAMESPACE, cacheKey(id));
            throw new UserNotFoundException();
        }
        return cached;
    }

    private User loadVisibleAggregate(TenantId tenantId, UserId id) {
        User user = userRepository.findById(tenantId, id)
                .orElseThrow(UserNotFoundException::new);
        if (user.isDeleted()) {
            throw new UserNotFoundException();
        }
        return user;
    }

    private static UserStatus parseQueryStatus(String rawStatus) {
        if (rawStatus == null || rawStatus.isBlank()) {
            return null;
        }
        UserStatus parsed = UserStatus.fromCode(rawStatus);
        if (parsed == UserStatus.DELETED) {
            throw new InvalidValueException("Deleted users cannot be queried through visible user filters");
        }
        return parsed;
    }

    private static String cacheKey(UserId id) {
        return Long.toString(id.value());
    }
}
