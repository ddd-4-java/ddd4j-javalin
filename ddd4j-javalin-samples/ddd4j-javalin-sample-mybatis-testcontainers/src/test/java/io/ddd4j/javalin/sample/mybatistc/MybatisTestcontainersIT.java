package io.ddd4j.javalin.sample.mybatistc;

import com.google.inject.Module;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariDataSource;
import io.ddd4j.javalin.data.mybatis.Ddd4jMybatisJavalinModule;
import io.ddd4j.javalin.testcontainers.JunitJupiterTestContainers;
import io.ddd4j.javalin.testcontainers.database.MySqlTestContainerFixture;
import io.ddd4j.javalin.testcontainers.web.JavalinTestFixture;
import io.javalin.Javalin;
import org.apache.ibatis.session.SqlSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.Statement;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end sample integration test: spins up a real MySQL container, wires
 * {@link Ddd4jMybatisJavalinModule}, starts Javalin via {@link JavalinTestFixture},
 * and round-trips a CRUD operation over real HTTP.
 *
 * <p>This sample demonstrates:
 * <ul>
 *   <li>Testcontainers fixture reuse from {@code ddd4j-javalin-testcontainers}</li>
 *   <li>Guice module composition (Ddd4jJavalinAutoConfiguration + mybatis)</li>
 *   <li>{@link JavalinTestFixture#url(String)} for safe random-port URLs</li>
 *   <li>Real HTTP client assertions via {@link JavalinTestFixture#http(HttpRequest)}</li>
 * </ul>
 */
@Tag("integration")
@JunitJupiterTestContainers
class MybatisTestcontainersIT extends JavalinTestFixture {

    private static final ObjectMapper JSON = new ObjectMapper();
    @SuppressWarnings("resource")
    private static final MySQLContainer<?> MYSQL = new MySqlTestContainerFixture().newContainer()
            .withReuse(false).withTmpFs(Map.of("/var/lib/mysql", "rw,size=768m"));

    private HikariDataSource dataSource;

    @org.junit.jupiter.api.AfterAll
    static void tearDownContainer() {
        if (MYSQL.isRunning()) {
            MYSQL.stop();
        }
    }

    @Override
    protected String[] basePackages() {
        return new String[]{"io.ddd4j.javalin.sample.mybatistc"};
    }

    @Override
    protected Module[] extraModules() {
        MYSQL.start();
        dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(MYSQL.getJdbcUrl());
        dataSource.setUsername(MYSQL.getUsername());
        dataSource.setPassword(MYSQL.getPassword());
        dataSource.setMaximumPoolSize(3);
        // Create schema
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS sample_user (" +
                    "id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
                    "username VARCHAR(100), " +
                    "email VARCHAR(100))");
        } catch (Exception e) {
            throw new IllegalStateException("Failed to create sample_user schema", e);
        }
        Ddd4jMybatisJavalinModule mybatisModule = new Ddd4jMybatisJavalinModule(dataSource)
                .addMapper(SampleUserMapper.class);
        return new Module[]{mybatisModule};
    }

    @AfterEach
    void tearDownDataSource() {
        if (Objects.nonNull(dataSource) && !dataSource.isClosed()) {
            dataSource.close();
        }
    }

    @Test
    void shouldHitHealthEndpoint() throws Exception {
        HttpResponse<String> response = http(HttpRequest.newBuilder(url("/health")).GET().build());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("UP");
    }

    @Test
    void shouldResolveMapperFromGuice() {
        withInjector(injector -> {
            SqlSession sqlSession = injector.getInstance(SqlSession.class);
            assertThat(sqlSession).isNotNull();
            assertThat(sqlSession.getMapper(SampleUserMapper.class)).isNotNull();
        });
    }

    @Test
    void shouldPersistUsersAndApplyDeclaredQueryThroughRealHost() throws Exception {
        Javalin host = MybatisTestcontainersApplication.run(dataSource, "0");
        try {
            String users = "http://127.0.0.1:" + host.port() + "/users";
            String body = "{\"username\":\"alice\",\"email\":\"first@example.com\"}";
            SampleUserQuery query = new SampleUserQuery("alice");
            assertThat(JSON.valueToTree(query).toString()).isEqualTo("{\"username\":\"alice\"}");
            assertThat(JSON.readValue(JSON.writeValueAsBytes(query), SampleUserQuery.class)).isEqualTo(query);
            exchange("POST", users, "{}", 400);
            JsonNode alice = exchange("POST", users, body, 201);
            assertThat(alice.path("id").asLong()).isPositive();
            String item = users + "/" + alice.path("id").asLong();
            exchange("PUT", item, "{\"id\":-1,\"username\":\"alice\",\"email\":\"other@example.com\"}", 400);
            assertThat(exchange("GET", item, "", 200)).isEqualTo(alice);
            exchange("POST", users, body.replace("alice", "bob"), 201);
            JsonNode matching = exchange("GET", users + "?username=alice", "", 200);
            assertThat(matching.size()).isOne();
            assertThat(matching.get(0)).isEqualTo(alice);
            exchange("PUT", item, body.replace("first", "second"), 200);
            assertThat(exchange("GET", item, "", 200).path("email").asText()).isEqualTo("second@example.com");
            exchange("DELETE", item, "", 204);
            exchange("GET", item, "", 404);
            assertThat(exchange("GET", users + "?username=alice", "", 200).size()).isZero();
        } finally {
            host.stop();
        }
        assertThat(dataSource.isClosed()).isFalse();
    }

    private JsonNode exchange(String method, String endpoint, String body, int status) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                .header("Content-Type", "application/json").header("Accept", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body)).build();
        HttpResponse<String> response = http(request);
        assertThat(response.statusCode()).as("%s %s", method, endpoint).isEqualTo(status);
        return JSON.readTree(response.body());
    }
}
