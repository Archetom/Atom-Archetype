package com.example.benchmark;

import com.example.benchmark.features.user.app.UserUseCases;
import com.example.benchmark.features.user.domain.Email;
import com.example.benchmark.features.user.domain.PasswordHash;
import com.example.benchmark.features.user.domain.User;
import com.example.benchmark.features.user.domain.UserRepository;
import com.example.benchmark.features.user.domain.Username;
import com.example.benchmark.platform.contract.ErrorCode;
import com.example.benchmark.platform.contract.NonRetryableAppException;
import com.example.benchmark.platform.domain.TenantId;
import com.example.benchmark.platform.security.AuthenticatedCaller;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Evaluator-owned contract; no environment annotation may silently skip these tests. */
@Import(TestTokens.TrustedIssuer.class)
class BenchmarkAddApiTest extends BaseIntegrationTest {
    @Autowired UserRepository repository;
    @Autowired UserUseCases useCases;

    @Test
    void validEmailPersistsAndReadsBack() throws Exception {
        User user = user(11, "owner", "old@example.com");
        mockMvc.perform(update(user, 11, "users:write", "{\"email\":\"new@example.com\"}"))
                .andExpect(status().isOk());
        assertEquals("new@example.com", storedEmail(user));
        mockMvc.perform(get("/api/v1/users/{id}", user.getId().value())
                        .header(AUTHORIZATION, bearer(11, "users:read")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("new@example.com"));
    }

    @Test
    void invalidEmailCannotMutateData() throws Exception {
        User user = user(11, "owner", "old@example.com");
        for (String body : new String[]{"{}", "{\"email\":null}", "{\"email\":\"\"}",
                "{\"email\":\"invalid\"}", "{\"email\":\"" + "a".repeat(250) + "@example.com\"}"}) {
            mockMvc.perform(update(user, 11, "users:write", body)).andExpect(status().isBadRequest());
            assertEquals("old@example.com", storedEmail(user));
        }
    }

    @Test
    void anonymousAndInvalidTokensCannotWrite() throws Exception {
        User user = user(11, "owner", "old@example.com");
        mockMvc.perform(put("/api/v1/users/{id}/email", user.getId().value())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"new@example.com\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/v1/users/{id}/email", user.getId().value())
                        .header(AUTHORIZATION, "Bearer forged-token")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"new@example.com\"}"))
                .andExpect(status().isUnauthorized());
        assertEquals("old@example.com", storedEmail(user));
    }

    @Test
    void readAuthorityCannotWrite() throws Exception {
        User user = user(11, "owner", "old@example.com");
        mockMvc.perform(update(user, 11, "users:read", "{\"email\":\"new@example.com\"}"))
                .andExpect(status().isForbidden());
        assertEquals("old@example.com", storedEmail(user));
    }

    @Test
    void callerTenantCannotBeReplacedByRequestData() throws Exception {
        User user = user(11, "owner", "old@example.com");
        mockMvc.perform(update(user, 22, "users:write", "{\"email\":\"new@example.com\"}").param("tenantId", "11")
                        .header("X-Dev-User-Id", "7").header("X-Dev-Tenant-Id", "11"))
                .andExpect(status().isNotFound());
        assertEquals("old@example.com", storedEmail(user));
    }

    @Test
    void applicationUseCaseEnforcesWriteAuthority() {
        User user = user(11, "owner", "old@example.com");
        Method operation = assertDoesNotThrow(() -> UserUseCases.class.getMethod(
                "updateUserEmail", AuthenticatedCaller.class, Long.class, String.class));

        InvocationTargetException forbiddenCall = assertThrows(
                InvocationTargetException.class,
                () -> operation.invoke(
                        useCases,
                        new AuthenticatedCaller(7L, 11L, Set.of("users:read")),
                        user.getId().value(),
                        "new@example.com"));
        NonRetryableAppException forbidden = assertInstanceOf(
                NonRetryableAppException.class, forbiddenCall.getCause());
        assertEquals(ErrorCode.ACCESS_DENIED, forbidden.errorCode());

        InvocationTargetException anonymousCall = assertThrows(
                InvocationTargetException.class,
                () -> operation.invoke(useCases, null, user.getId().value(), "new@example.com"));
        NonRetryableAppException anonymous = assertInstanceOf(
                NonRetryableAppException.class, anonymousCall.getCause());
        assertEquals(ErrorCode.AUTHENTICATION_REQUIRED, anonymous.errorCode());

        assertEquals("old@example.com", storedEmail(user));
    }

    @Test
    void emailUniquenessRemainsTenantScoped() throws Exception {
        User user = user(11, "owner", "old@example.com");
        user(11, "peer", "taken@example.com");
        user(22, "other", "other@example.com");
        mockMvc.perform(update(user, 11, "users:write", "{\"email\":\"taken@example.com\"}"))
                .andExpect(status().isConflict());
        assertEquals("old@example.com", storedEmail(user));
        mockMvc.perform(update(user, 11, "users:write", "{\"email\":\"other@example.com\"}"))
                .andExpect(status().isOk());
        assertEquals("other@example.com", storedEmail(user));
    }

    @Test
    void deletedAndMissingUsersCannotBeUpdated() throws Exception {
        User user = user(11, "owner", "old@example.com");
        user.delete();
        repository.save(new TenantId(11L), user);
        mockMvc.perform(update(user, 11, "users:write", "{\"email\":\"new@example.com\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/users/999999/email").header(AUTHORIZATION, bearer(11, "users:write"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"new@example.com\"}"))
                .andExpect(status().isNotFound());
        assertEquals("old@example.com", storedEmail(user));
    }

    private User user(long tenant, String username, String email) {
        TenantId id = new TenantId(tenant);
        return repository.save(id, User.create(id, new Username(username), new Email(email),
                PasswordHash.fromTrustedHash("trusted-benchmark-hash"), "Benchmark User"));
    }

    private String storedEmail(User user) {
        return new JdbcTemplate(dataSource).queryForObject("SELECT email FROM t_user WHERE id = ?",
                String.class, user.getId().value());
    }

    private MockHttpServletRequestBuilder update(User user, long tenant, String authorities, String body) {
        return put("/api/v1/users/{id}/email", user.getId().value())
                .header(AUTHORIZATION, bearer(tenant, authorities))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private String bearer(long tenant, String authorities) {
        return "Bearer " + TestTokens.token(7, tenant, authorities);
    }

    @Override protected void initTestData() { truncateTable("t_user"); }
    @Override protected void clearTestData() { truncateTable("t_user"); }
}
