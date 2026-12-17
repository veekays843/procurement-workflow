package io.github.veekays843.procurement.integration;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;

import java.sql.DriverManager;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Boots the whole application against a real PostgreSQL, so row-level security, grants and
 * migrations are exercised exactly as in production.
 *
 * <p>By default a PostgreSQL container is started with Testcontainers (needs Docker). To use
 * an existing server instead, set {@code TEST_DB_ADMIN_URL} (for example
 * {@code jdbc:postgresql://localhost:5432/postgres}) and optionally {@code TEST_DB_USER} and
 * {@code TEST_DB_PASSWORD}; a fresh database is created for the run.
 */
@SpringBootTest
@AutoConfigureMockMvc
abstract class IntegrationTest {

    static final UUID NORTHWIND = UUID.fromString("11111111-1111-1111-1111-111111111111");
    static final UUID CONTOSO = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private static final String APP_PASSWORD = "app-" + UUID.randomUUID();
    private static final String URL;
    private static final String OWNER;
    private static final String OWNER_PASSWORD;

    static {
        String adminUrl = System.getenv("TEST_DB_ADMIN_URL");
        if (adminUrl != null) {
            OWNER = System.getenv().getOrDefault("TEST_DB_USER", "postgres");
            OWNER_PASSWORD = System.getenv().getOrDefault("TEST_DB_PASSWORD", "");
            String database = "procurement_test_" + System.currentTimeMillis();
            try (var connection = DriverManager.getConnection(adminUrl, OWNER, OWNER_PASSWORD)) {
                connection.createStatement().execute("create database " + database);
            } catch (Exception e) {
                throw new IllegalStateException("Could not create the test database", e);
            }
            URL = adminUrl.substring(0, adminUrl.lastIndexOf('/') + 1) + database;
        } else {
            PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");
            postgres.start();
            URL = postgres.getJdbcUrl();
            OWNER = postgres.getUsername();
            OWNER_PASSWORD = postgres.getPassword();
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> URL);
        registry.add("spring.datasource.password", () -> APP_PASSWORD);
        registry.add("spring.flyway.user", () -> OWNER);
        registry.add("spring.flyway.password", () -> OWNER_PASSWORD);
        registry.add("spring.flyway.placeholders.app_password", () -> APP_PASSWORD);
        registry.add("app.jwt.secret", () -> "test-only-secret-that-is-at-least-32-characters");
    }

    @Autowired
    MockMvc mvc;

    String token(String username) throws Exception {
        String body = mvc.perform(post("/api/auth/token").with(httpBasic(username, "password")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    ResultActions postAs(String username, String path, String json) throws Exception {
        return mvc.perform(post(path).header("Authorization", "Bearer " + token(username))
                .contentType(MediaType.APPLICATION_JSON).content(json == null ? "" : json));
    }

    ResultActions putAs(String username, String path, String json) throws Exception {
        return mvc.perform(put(path).header("Authorization", "Bearer " + token(username))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    ResultActions getAs(String username, String path) throws Exception {
        return mvc.perform(get(path).header("Authorization", "Bearer " + token(username)));
    }

    /** Creates a requisition as {@code username} with one line and returns its id. */
    String createRequisition(String username, int quantity, long unitPriceCents) throws Exception {
        String body = postAs(username, "/api/requisitions", """
                {"title": "Office supplies", "lines": [
                  {"description": "Printer paper (box)", "quantity": %d, "unitPriceCents": %d}]}
                """.formatted(quantity, unitPriceCents))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }
}
