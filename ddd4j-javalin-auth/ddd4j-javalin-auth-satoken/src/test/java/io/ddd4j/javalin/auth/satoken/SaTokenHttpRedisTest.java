package io.ddd4j.javalin.auth.satoken;

import cn.dev33.satoken.config.SaTokenConfig;
import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.dao.SaTokenDaoForRedisson;
import cn.dev33.satoken.json.SaJsonTemplate;
import cn.dev33.satoken.json.SaJsonTemplateForJackson;
import com.google.inject.AbstractModule;
import io.ddd4j.auth.satoken.config.SaTokenAuthenticationMode;
import io.ddd4j.auth.satoken.config.SaTokenSecurityProperties;
import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.ddd4j.core.auth.AuthPrincipal;
import io.ddd4j.core.auth.AuthRequest;
import io.ddd4j.core.exception.AuthorizationException;
import io.ddd4j.core.subject.SubjectDataProvider;
import io.ddd4j.core.util.SubjectKit;
import io.ddd4j.javalin.web.Ddd4jJavalinApplication;
import io.ddd4j.javalin.web.Ddd4jJavalinProperties;
import io.ddd4j.web.core.auth.AuthenticationMode;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.redisson.config.Config;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfSystemProperty(named = "ddd4j.test.redis.port", matches = "[0-9]+")
class SaTokenHttpRedisTest {

    private static final String HEADER = "javalin-p1-token";
    private static final String REALM = "customer";
    private static final String PREFIX = HEADER + ":" + REALM + ":";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static RedissonClient redis;

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();


    private static Javalin server;

    private final URI baseUri = URI.create("http://127.0.0.1:" + server.port());

    @BeforeAll
    static void start() {
        Config config = new Config();
        config.useSingleServer().setAddress("redis://127.0.0.1:" + Integer.getInteger("ddd4j.test.redis.port"));
        redis = Redisson.create(config);
        var properties = new SaTokenSecurityProperties();
        properties.setTokenNamespace("javalin-p1");
        properties.setLoginType(REALM);
        properties.setTokenTtlSeconds(180);
        properties.setActiveTimeoutSeconds(90);
        properties.setAuthenticationMode(SaTokenAuthenticationMode.JWT_SIMPLE);
        properties.setJwtSecretKey("local-javalin-test-signing-secret-over-32-bytes");
        properties.setJwtIssuer("orders");
        properties.setJwtAudience("web");
        var bindings = new AbstractModule() {
            @Override
            protected void configure() {
                bind(SaTokenSecurityProperties.class).toInstance(properties);
                bind(SubjectDataProvider.class).toInstance(new Permissions());
                bind(SaTokenDao.class).toInstance(new SaTokenDaoForRedisson(redis));
                bind(SaJsonTemplate.class).toInstance(new SaJsonTemplateForJackson());
                bind(SaTokenConfig.class).toInstance(new SaTokenConfig()
                        .setTokenPrefix("Bearer").setIsReadCookie(false).setIsPrint(false));
            }
        };
        var serverProperties = new Ddd4jJavalinProperties();
        serverProperties.setHost("127.0.0.1");
        serverProperties.setPort(0);
        serverProperties.setDefaultAuthenticationMode(AuthenticationMode.DISABLED);
        server = Ddd4jJavalinApplication.run(
                serverProperties, new String[0], "", new Ddd4jSaTokenJavalinModule(), bindings);
        server.unsafe.routes.post("/p1/login", ctx -> ctx.json(login()));
        server.unsafe.routes.get("/p1/allowed", ctx -> {
            StpUtil.checkPermission("orders:read");
            StpUtil.checkRole("reader");
            ctx.result("allowed");
        });
        server.unsafe.routes.get("/p1/role", ctx -> StpUtil.checkRole("manager"));
        server.unsafe.routes.get("/p1/permission", ctx -> StpUtil.checkPermission("orders:delete"));
        server.unsafe.routes.get("/p1/ddd-forbidden", ctx -> {
            StpUtil.checkLogin();
            throw new AuthorizationException("test domain authorization");
        });
        server.unsafe.routes.post("/p1/refresh", ctx -> ctx.json(Map.of("token", SubjectKit.refresh())));
        server.unsafe.routes.post("/p1/logout", ctx -> {
            StpUtil.checkLogin();
            SubjectKit.logout();
            ctx.status(204);
        });
    }

    @AfterAll
    static void stop() {

        if (Objects.nonNull(server)) {
            server.stop();
        }

        if (Objects.nonNull(redis)) {
            redis.shutdown();
        }
    }

    @Test
    void rejectsMissingAndMalformedCredentials() throws Exception {
        expect("GET", "/allowed", null, 401);
        expect("POST", "/refresh", null, 401);
        String invalid = "malformed-test-token";
        HttpResponse<String> rejected = expect("GET", "/allowed", invalid, 401);
        assertThat(rejected.body()).doesNotContain(invalid);
        assertThat(JSON.readTree(rejected.body()).hasNonNull("code")).isTrue();
        assertThat(JSON.readTree(rejected.body()).hasNonNull("msg")).isTrue();
    }

    @Test
    void logsInAuthorizesRenewsAndRevokesUsingRedis() throws Exception {
        String token = JSON.readTree(expect("POST", "/login", null, 200).body()).path("token").asText();
        assertThat(token.split("[.]")).hasSize(3);
        String mapping = PREFIX + "token:" + token;
        String account = PREFIX + "session:42";
        String active = PREFIX + "last-active:" + token;
        String tokenSession = PREFIX + "token-session:" + token;
        List<String> keys = List.of(mapping, account, active, tokenSession);
        assertThat(redis.getBucket(mapping, StringCodec.INSTANCE).get()).isEqualTo("42");
        for (String key : keys) {
            assertThat(redis.getBucket(key).remainTimeToLive()).as(key).isBetween(38_000L, 45_000L);
        }
        assertThat(redis.getBucket(HEADER + ":admin:token:" + token).isExists()).isFalse();
        expect("GET", "/allowed", token, 200);
        expect("GET", "/role", token, 403);
        expect("GET", "/permission", token, 403);
        HttpResponse<String> denied = expect("GET", "/ddd-forbidden", token, 403);
        assertThat(JSON.readTree(denied.body()).hasNonNull("msg")).isTrue();
        expect("GET", "/allowed", null, 401);

        Object lastActive = redis.getBucket(active, StringCodec.INSTANCE).get();
        JsonNode refreshed = JSON.readTree(expect("POST", "/refresh", token, 200).body());
        assertThat(refreshed.path("token").asText()).isEqualTo(token);
        assertThat(redis.getBucket(active, StringCodec.INSTANCE).get()).isEqualTo(lastActive);
        for (String key : keys) {
            assertThat(redis.getBucket(key).remainTimeToLive()).as(key).isBetween(173_000L, 180_000L);
        }

        expect("POST", "/logout", token, 204);
        assertThat(redis.getKeys().countExists(keys.toArray(String[]::new))).isZero();
        expect("GET", "/allowed", token, 401);
        expect("POST", "/refresh", token, 401);
    }

    private HttpResponse<String> expect(String method, String path, String token, int expected) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(baseUri.resolve("/p1" + path))
                .timeout(Duration.ofSeconds(10)).method(method, HttpRequest.BodyPublishers.noBody());
        if (Objects.nonNull(token)) {
            request.header(HEADER, "Bearer " + token);
        }
        HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as("%s %s", method, path).isEqualTo(expected);
        return response;
    }

    private static Map<String, String> login() {
        AuthRequest request = AuthRequest.of("42").setTimeout(45)
                .setPrincipal(new AuthPrincipal().setLoginId("42").setUserId("tester"));
        request.getSessionConfig().setCreateTokenSessionNow(true);
        return Map.of("token", SubjectKit.getSubject().login(request));
    }


    static class Permissions implements SubjectDataProvider {

        @Override
        public List<String> getRoleList(AuthPrincipal principal) {
            return "tester".equals(principal.getUserId()) ? List.of("reader") : List.of();
        }

        @Override
        public List<String> getPermissionList(AuthPrincipal principal) {
            return "tester".equals(principal.getUserId()) ? List.of("orders:read") : List.of();
        }
    }
}
