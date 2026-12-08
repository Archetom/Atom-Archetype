package ${package}.features.user.adapter;

import ${package}.features.user.app.UserQueryRepository;
import ${package}.features.user.app.UserView;
import ${package}.features.user.domain.Email;
import ${package}.features.user.domain.PasswordHash;
import ${package}.features.user.domain.PhoneNumber;
import ${package}.features.user.domain.User;
import ${package}.features.user.domain.UserAlreadyExistsException;
import ${package}.features.user.domain.UserId;
import ${package}.features.user.domain.UserRepository;
import ${package}.features.user.domain.UserStatus;
import ${package}.features.user.domain.Username;
import ${package}.platform.contract.PageResult;
import ${package}.platform.domain.TenantId;
import ${package}.platform.persistence.TenantJdbcSupport;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Package-private persistence adapter implementing both the domain write port
 * ({@link UserRepository}) and the lightweight CQRS read port ({@link UserQueryRepository}).
 *
 * <p>Uses {@link TenantJdbcSupport} exclusively so every SQL statement is explicitly
 * scoped by {@code tenant_id = :tenantId}.</p>
 */
@Repository
class JdbcUserRepository implements UserRepository, UserQueryRepository {

    private static final String USERNAME_UNIQUE_CONSTRAINT = "uk_t_user_tenant_username";
    private static final String EMAIL_UNIQUE_CONSTRAINT = "uk_t_user_tenant_email";

    private static final String SELECT_COLUMNS = """
            id, tenant_id, username, email, phone_number, password_hash,
            real_name, status, external_id, is_external_user, is_admin,
            version, created_time, updated_time
            """;

    private static final String VIEW_COLUMNS = """
            id, username, email, phone_number, real_name, status,
            external_id, is_external_user, is_admin, created_time, updated_time
            """;

    private static final RowMapper<User> AGGREGATE_ROW_MAPPER = JdbcUserRepository::mapAggregate;
    private static final RowMapper<UserView> VIEW_ROW_MAPPER = JdbcUserRepository::mapView;

    private final TenantJdbcSupport tenantJdbc;

    JdbcUserRepository(TenantJdbcSupport tenantJdbc) {
        this.tenantJdbc = Objects.requireNonNull(tenantJdbc, "tenantJdbc must not be null");
    }

    @Override
    public User save(TenantId tenantId, User user) {
        TenantJdbcSupport.requireTenant(tenantId);
        Objects.requireNonNull(user, "user must not be null");
        if (!tenantId.equals(user.getTenantId())) {
            throw new IllegalArgumentException("Aggregate tenant does not match repository tenant scope");
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime createdTime = user.getCreatedTime() != null ? user.getCreatedTime() : now;
        String phone = user.getPhoneNumber() != null ? user.getPhoneNumber().value() : null;

        try {
            if (user.getId() == null) {
                JdbcClient.StatementSpec insert = tenantJdbc.sql(tenantId, """
                        INSERT INTO t_user (
                            tenant_id, username, email, phone_number, password_hash,
                            real_name, status, external_id, is_external_user, is_admin,
                            version, created_time, updated_time
                        ) VALUES (
                            :tenantId, :username, :email, :phoneNumber, :passwordHash,
                            :realName, :status, :externalId, :externalUser, :admin,
                            0, :createdTime, :updatedTime
                        )
                        """)
                        .param("username", user.getUsername().value())
                        .param("email", user.getEmail().value())
                        .param("phoneNumber", phone)
                        .param("passwordHash", user.getPasswordHash().value())
                        .param("realName", user.getRealName())
                        .param("status", user.getStatus().code())
                        .param("externalId", user.getExternalId())
                        .param("externalUser", user.isExternalUser())
                        .param("admin", user.isAdmin())
                        .param("createdTime", createdTime)
                        .param("updatedTime", now);
                long generatedId = tenantJdbc.insertAndReturnId(tenantId, insert);
                user.onPersisted(new UserId(generatedId), 0L, createdTime, now);
            } else {
                long expectedVersion = user.getVersion() != null ? user.getVersion() : 0L;
                long nextVersion = expectedVersion + 1L;
                JdbcClient.StatementSpec update = tenantJdbc.sql(tenantId, """
                        UPDATE t_user
                           SET username = :username,
                               email = :email,
                               phone_number = :phoneNumber,
                               password_hash = :passwordHash,
                               real_name = :realName,
                               status = :status,
                               external_id = :externalId,
                               is_external_user = :externalUser,
                               is_admin = :admin,
                               version = :nextVersion,
                               updated_time = :updatedTime
                         WHERE id = :id
                           AND tenant_id = :tenantId
                           AND version = :expectedVersion
                        """)
                        .param("id", user.getId().value())
                        .param("username", user.getUsername().value())
                        .param("email", user.getEmail().value())
                        .param("phoneNumber", phone)
                        .param("passwordHash", user.getPasswordHash().value())
                        .param("realName", user.getRealName())
                        .param("status", user.getStatus().code())
                        .param("externalId", user.getExternalId())
                        .param("externalUser", user.isExternalUser())
                        .param("admin", user.isAdmin())
                        .param("nextVersion", nextVersion)
                        .param("updatedTime", now)
                        .param("expectedVersion", expectedVersion);
                tenantJdbc.updateWithOptimisticLock(tenantId, update);
                user.onPersisted(user.getId(), nextVersion, createdTime, now);
            }
            return user;
        } catch (DuplicateKeyException exception) {
            throw translateDuplicateKey(exception);
        }
    }

    @Override
    public Optional<User> findById(TenantId tenantId, UserId userId) {
        TenantJdbcSupport.requireTenant(tenantId);
        if (userId == null) {
            return Optional.empty();
        }
        return tenantJdbc.sql(tenantId,
                        "SELECT " + SELECT_COLUMNS + " FROM t_user WHERE tenant_id = :tenantId AND id = :id")
                .param("id", userId.value())
                .query(AGGREGATE_ROW_MAPPER)
                .optional();
    }

    @Override
    public boolean existsByUsername(TenantId tenantId, String username) {
        TenantJdbcSupport.requireTenant(tenantId);
        if (username == null || username.isBlank()) {
            return false;
        }
        long count = tenantJdbc.sql(tenantId,
                        "SELECT COUNT(*) FROM t_user WHERE tenant_id = :tenantId AND username = :username")
                .param("username", username.trim())
                .query(Long.class)
                .single();
        return count > 0;
    }

    @Override
    public boolean existsByEmail(TenantId tenantId, String email) {
        TenantJdbcSupport.requireTenant(tenantId);
        if (email == null || email.isBlank()) {
            return false;
        }
        long count = tenantJdbc.sql(tenantId,
                        "SELECT COUNT(*) FROM t_user WHERE tenant_id = :tenantId AND email = :email")
                .param("email", email.trim())
                .query(Long.class)
                .single();
        return count > 0;
    }

    @Override
    public Optional<UserView> findVisibleById(TenantId tenantId, UserId userId) {
        TenantJdbcSupport.requireTenant(tenantId);
        if (userId == null) {
            return Optional.empty();
        }
        return tenantJdbc.sql(tenantId,
                        "SELECT " + VIEW_COLUMNS
                                + " FROM t_user WHERE tenant_id = :tenantId AND id = :id AND status <> 'DELETED'")
                .param("id", userId.value())
                .query(VIEW_ROW_MAPPER)
                .optional();
    }

    @Override
    public PageResult<UserView> queryVisibleUsers(
            TenantId tenantId,
            String username,
            String email,
            UserStatus status,
            int page,
            int size
    ) {
        TenantJdbcSupport.requireTenant(tenantId);
        StringBuilder where = new StringBuilder(" WHERE tenant_id = :tenantId AND status <> 'DELETED'");
        Map<String, Object> extraParams = new HashMap<>();

        if (username != null && !username.isBlank()) {
            where.append(" AND username LIKE :username ESCAPE '!'");
            extraParams.put("username", "%" + escapeLike(username.trim()) + "%");
        }
        if (email != null && !email.isBlank()) {
            where.append(" AND email LIKE :email ESCAPE '!'");
            extraParams.put("email", "%" + escapeLike(email.trim()) + "%");
        }
        if (status != null) {
            where.append(" AND status = :status");
            extraParams.put("status", status.code());
        }

        long total = tenantJdbc.sql(tenantId, "SELECT COUNT(*) FROM t_user" + where)
                .params(extraParams)
                .query(Long.class)
                .single();
        if (total == 0L) {
            return new PageResult<>(List.of(), 0L, page, size);
        }

        long offset = (long) (page - 1) * size;
        List<UserView> items = tenantJdbc.sql(tenantId,
                        "SELECT " + VIEW_COLUMNS + " FROM t_user" + where
                                + " ORDER BY created_time DESC, id DESC LIMIT :limit OFFSET :offset")
                .params(extraParams)
                .param("limit", size)
                .param("offset", offset)
                .query(VIEW_ROW_MAPPER)
                .list();

        return new PageResult<>(items, total, page, size);
    }

    private static User mapAggregate(ResultSet rs, int rowNum) throws SQLException {
        String rawPhone = rs.getString("phone_number");
        User.UserSnapshot snapshot = new User.UserSnapshot(
                new UserId(rs.getLong("id")),
                new Username(rs.getString("username")),
                new Email(rs.getString("email")),
                (rawPhone == null || rawPhone.isBlank()) ? null : new PhoneNumber(rawPhone),
                PasswordHash.fromTrustedHash(rs.getString("password_hash")),
                rs.getString("real_name"),
                UserStatus.fromCode(rs.getString("status")),
                new TenantId(rs.getLong("tenant_id")),
                rs.getString("external_id"),
                rs.getBoolean("is_external_user"),
                rs.getBoolean("is_admin"),
                rs.getLong("version"),
                rs.getObject("created_time", LocalDateTime.class),
                rs.getObject("updated_time", LocalDateTime.class));
        return User.reconstitute(snapshot);
    }

    private static UserView mapView(ResultSet rs, int rowNum) throws SQLException {
        UserStatus status = UserStatus.fromCode(rs.getString("status"));
        return new UserView(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("email"),
                PhoneNumber.mask(rs.getString("phone_number")),
                rs.getString("real_name"),
                status.code(),
                status.displayName(),
                status == UserStatus.ACTIVE,
                rs.getString("external_id"),
                rs.getBoolean("is_external_user"),
                rs.getBoolean("is_admin"),
                rs.getObject("created_time", LocalDateTime.class),
                rs.getObject("updated_time", LocalDateTime.class));
    }

    private static UserAlreadyExistsException translateDuplicateKey(DuplicateKeyException exception) {
        if (TenantJdbcSupport.isConstraintViolation(exception, USERNAME_UNIQUE_CONSTRAINT)) {
            return UserAlreadyExistsException.usernameExists();
        }
        if (TenantJdbcSupport.isConstraintViolation(exception, EMAIL_UNIQUE_CONSTRAINT)) {
            return UserAlreadyExistsException.emailExists();
        }
        return new UserAlreadyExistsException("User already exists");
    }

    private static String escapeLike(String value) {
        return value
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }
}
