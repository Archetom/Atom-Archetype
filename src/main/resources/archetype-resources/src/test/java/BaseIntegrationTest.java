package ${package};

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test scaffold backed by a shared MySQL Testcontainer pinned to {@code docker-compose.yml}.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        classes = {Bootstrap.class}
)
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    protected static final MySQLContainer MYSQL = new MySQLContainer(composeImage("mysql"))
            .withDatabaseName("test_db")
            .withUsername("test_user")
            .withPassword("test_password")
            .withStartupTimeout(Duration.ofMinutes(2));

    static {
        MYSQL.start();
    }

    protected static MySQLContainer mysqlContainer() {
        return MYSQL;
    }

    private static DockerImageName composeImage(String service) {
        Path composeFile = findComposeFile();
        try (Reader reader = Files.newBufferedReader(composeFile, StandardCharsets.UTF_8)) {
            Map<String, Map<String, Map<String, Object>>> compose =
                    new Yaml(new SafeConstructor(new LoaderOptions())).load(reader);
            Map<String, Object> definition = compose.get("services").get(service);
            if (definition == null || !(definition.get("image") instanceof String image)) {
                throw new IllegalStateException(composeFile + " does not define services." + service + ".image");
            }
            return DockerImageName.parse(image);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static Path findComposeFile() {
        Path start = Path.of("").toAbsolutePath();
        for (Path directory = start; directory != null; directory = directory.getParent()) {
            Path candidate = directory.resolve("docker-compose.yml");
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("docker-compose.yml not found in " + start + " or its parents");
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.datasource.driver-class-name", MYSQL::getDriverClassName);
        registry.add("atom.redis.enabled", () -> "false");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired(required = false)
    protected MockMvc mockMvc;

    @Autowired(required = false)
    protected ObjectMapper objectMapper;

    @Autowired(required = false)
    protected DataSource dataSource;

    @BeforeEach
    void setUpIntegration() {
        initTestData();
    }

    @AfterEach
    void tearDownIntegration() {
        clearTestData();
    }

    protected ResultActions performGet(String url, Object... params) throws Exception {
        return mockMvc.perform(withTestActor(get(url, params).contentType(MediaType.APPLICATION_JSON)));
    }

    protected ResultActions performGetWithParams(String url, Map<String, String> params) throws Exception {
        MockHttpServletRequestBuilder request = get(url);
        params.forEach(request::param);
        return mockMvc.perform(withTestActor(request.contentType(MediaType.APPLICATION_JSON)));
    }

    protected ResultActions performPost(String url, Object requestBody) throws Exception {
        return mockMvc.perform(withTestActor(post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(requestBody))));
    }

    protected ResultActions performPut(String url, Object requestBody) throws Exception {
        return mockMvc.perform(withTestActor(put(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(requestBody))));
    }

    protected ResultActions performDelete(String url, Object... params) throws Exception {
        return mockMvc.perform(withTestActor(delete(url, params).contentType(MediaType.APPLICATION_JSON)));
    }

    protected ResultActions assertSuccess(ResultActions resultActions) throws Exception {
        return resultActions.andExpect(status().isOk());
    }

    protected ResultActions assertValidationError(ResultActions resultActions) throws Exception {
        return resultActions.andExpect(status().isBadRequest());
    }

    protected void executeSql(String sql) {
        if (dataSource == null) {
            return;
        }
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        } catch (SQLException exception) {
            throw new RuntimeException("Failed to execute SQL: " + sql, exception);
        }
    }

    protected void truncateTable(String tableName) {
        executeSql("TRUNCATE TABLE " + tableName);
    }

    protected String toJson(Object object) {
        try {
            return objectMapper != null ? objectMapper.writeValueAsString(object) : "";
        } catch (Exception exception) {
            throw new RuntimeException("Failed to serialize object to JSON", exception);
        }
    }

    protected <T> T fromJson(String json, Class<T> clazz) {
        try {
            return objectMapper != null ? objectMapper.readValue(json, clazz) : null;
        } catch (Exception exception) {
            throw new RuntimeException("Failed to deserialize JSON", exception);
        }
    }

    protected <T> T fromJson(String json, TypeReference<T> typeRef) {
        try {
            return objectMapper != null ? objectMapper.readValue(json, typeRef) : null;
        } catch (Exception exception) {
            throw new RuntimeException("Failed to deserialize JSON", exception);
        }
    }

    protected void initTestData() {
    }

    protected void clearTestData() {
    }

    protected MockHttpServletRequestBuilder withTestActor(MockHttpServletRequestBuilder request) {
        return request
                .header("X-Dev-User-Id", "888888")
                .header("X-Dev-Tenant-Id", "999999");
    }
}
