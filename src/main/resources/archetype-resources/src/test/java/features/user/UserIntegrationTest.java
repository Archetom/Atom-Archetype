#set( $dollar = '$' )
package ${package}.features.user;

import ${package}.BaseIntegrationTest;
import ${package}.TestTokens;
import ${package}.features.user.app.CreateUserCommand;
import ${package}.features.user.app.UserAuthorities;
import ${package}.features.user.app.UserView;
import ${package}.features.user.domain.Email;
import ${package}.features.user.domain.PasswordHash;
import ${package}.features.user.domain.User;
import ${package}.features.user.domain.UserAlreadyExistsException;
import ${package}.features.user.domain.UserId;
import ${package}.features.user.domain.UserRepository;
import ${package}.features.user.domain.UserStatus;
import ${package}.features.user.domain.Username;
import ${package}.platform.domain.AggregateVersionConflictException;
import ${package}.platform.domain.TenantId;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end HTTP, security, Flyway, tenant-isolation, and optimistic-locking integration tests
 * for the bundled {@code features.user} vertical slice.
 */
@EnabledIfEnvironmentVariable(named = "CI", matches = "true")
@Import(TestTokens.TrustedIssuer.class)
class UserIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void flywayCreatesAuthoritativeSchemaWithoutDeletedTimeColumn() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        Integer migrations = jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = 1", Integer.class);
        Integer versionColumns = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns "
                        + "WHERE table_schema = DATABASE() AND table_name = 't_user' AND column_name = 'version'",
                Integer.class);
        Integer deletedColumns = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns "
                        + "WHERE table_schema = DATABASE() AND table_name = 't_user' AND column_name = 'deleted_time'",
                Integer.class);

        assertTrue(migrations != null && migrations >= 1);
        assertEquals(1, versionColumns);
        assertEquals(0, deletedColumns);
    }

    @Test
    void openApiDocumentsUserEndpointsAndConflictResponse() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("${dollar}['paths']['/api/v1/users']['get']['summary']")
                        .value("Query visible users"))
                .andExpect(jsonPath("${dollar}['paths']['/api/v1/users']['post']['responses']['409']")
                        .exists());
    }

    @Test
    void enforcesAuthenticationAndRouteAuthorities() throws Exception {
        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/users").header("X-Dev-User-Id", "888888"))
                .andExpect(status().isUnauthorized());

        String readOnlyJwt = TestTokens.token(10L, 20L, UserAuthorities.READ);
        CreateUserCommand cmd = new CreateUserCommand("alice", "alice@example.com", null, "Password123", "Alice");
        mockMvc.perform(post("/api/v1/users")
                        .header(AUTHORIZATION, "Bearer " + readOnlyJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(cmd)))
                .andExpect(status().isForbidden());
    }

    @Test
    void fullHttpLifecycleIsolatesTenantsAndMasksPhoneNumbers() throws Exception {
        CreateUserCommand createCmd = new CreateUserCommand(
                "newuser", "newuser@example.com", "+8613800138000", "Password123", "New User");

        ResultActions createdRes = performPost("/api/v1/users", createCmd)
                .andExpect(status().isOk())
                .andExpect(jsonPath("${dollar}.username").value("newuser"))
                .andExpect(jsonPath("${dollar}.email").value("newuser@example.com"))
                .andExpect(jsonPath("${dollar}.maskedPhoneNumber").value("+861******8000"))
                .andExpect(jsonPath("${dollar}.status").value("ACTIVE"))
                .andExpect(jsonPath("${dollar}.tenantId").doesNotExist());

        UserView created = fromJson(createdRes.andReturn().getResponse().getContentAsString(), UserView.class);

        // Duplicate username in same tenant -> 409
        performPost("/api/v1/users", new CreateUserCommand(
                "newuser", "other@example.com", null, "Password123", "Other"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("${dollar}.errMsg").value(Matchers.containsString("Username already exists")));

        // Cross-tenant read with another tenant's bearer token -> 404
        String otherTenantJwt = TestTokens.token(55L, 777777L, UserAuthorities.READ);
        mockMvc.perform(get("/api/v1/users/{id}", created.id())
                        .header(AUTHORIZATION, "Bearer " + otherTenantJwt))
                .andExpect(status().isNotFound());

        // Paginated query finds visible user
        performGet("/api/v1/users")
                .andExpect(status().isOk())
                .andExpect(jsonPath("${dollar}.total").value(1))
                .andExpect(jsonPath("${dollar}.items[0].username").value("newuser"));

        // Status transition via PUT
        mockMvc.perform(withTestActor(put("/api/v1/users/{id}/status", created.id())
                        .param("status", "LOCKED")))
                .andExpect(status().isOk());

        performGet("/api/v1/users/{id}", created.id())
                .andExpect(status().isOk())
                .andExpect(jsonPath("${dollar}.status").value("LOCKED"));

        // Soft-delete hides user from GET and list queries
        performDelete("/api/v1/users/{id}", created.id())
                .andExpect(status().isOk());

        performGet("/api/v1/users/{id}", created.id())
                .andExpect(status().isNotFound());
        performGet("/api/v1/users")
                .andExpect(status().isOk())
                .andExpect(jsonPath("${dollar}.total").value(0));
    }

    @Test
    void repositoryEnforcesTenantIsolationUniqueTranslationAndOptimisticLocking() {
        TenantId tenantA = new TenantId(1L);
        TenantId tenantB = new TenantId(2L);

        User savedA = userRepository.save(tenantA, newDomainUser(tenantA, "alice", "alice@example.com"));
        assertNotNull(savedA.getId());
        assertEquals(0L, savedA.getVersion());
        assertTrue(userRepository.findById(tenantA, savedA.getId()).isPresent());
        assertTrue(userRepository.findById(tenantB, savedA.getId()).isEmpty());

        // Same username/email in tenant B succeeds
        assertDoesNotThrow(() -> userRepository.save(tenantB, newDomainUser(tenantB, "alice", "alice@example.com")));

        // Duplicate email in tenant A translates to UserAlreadyExistsException
        UserAlreadyExistsException emailConflict = assertThrows(
                UserAlreadyExistsException.class,
                () -> userRepository.save(tenantA, newDomainUser(tenantA, "alice2", "alice@example.com")));
        assertEquals("Email already exists", emailConflict.getMessage());

        // Concurrent stale update throws AggregateVersionConflictException
        User first = userRepository.findById(tenantA, savedA.getId()).orElseThrow();
        User stale = userRepository.findById(tenantA, savedA.getId()).orElseThrow();

        first.lock("security review");
        userRepository.save(tenantA, first);
        assertEquals(1L, first.getVersion());

        stale.changeStatus(UserStatus.INACTIVE, "stale update");
        assertThrows(AggregateVersionConflictException.class, () -> userRepository.save(tenantA, stale));

        // Soft delete persists UserStatus.DELETED
        User reloaded = userRepository.findById(tenantA, new UserId(savedA.getId().value())).orElseThrow();
        reloaded.delete();
        userRepository.save(tenantA, reloaded);
        assertTrue(userRepository.findById(tenantA, savedA.getId()).orElseThrow().isDeleted());
    }

    private static User newDomainUser(TenantId tenantId, String username, String email) {
        return User.create(
                tenantId,
                new Username(username),
                new Email(email),
                PasswordHash.fromTrustedHash("encrypted-password-hash"),
                "Test User");
    }

    @Override
    protected void initTestData() {
        truncateTable("t_user");
    }

    @Override
    protected void clearTestData() {
        truncateTable("t_user");
    }
}
