package io.ddd4j.javalin.sample.bootstrap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.eventbus.Subscribe;
import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.core.util.SubjectKit;
import io.ddd4j.javalin.sample.domain.trade.event.TradeOrderPaymentConfirmed;
import io.ddd4j.javalin.sample.infrastructure.r2dbc.R2dbcTradeSession;
import io.ddd4j.javalin.sample.testkit.CatalogScenarios;
import io.ddd4j.javalin.sample.testkit.SampleHttpTransport;
import io.javalin.Javalin;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class CatalogHttpIT {
    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36")
            .withDatabaseName("ddd4j_catalog")
            .withTmpFs(Map.of("/var/lib/mysql", "rw,size=768m"));
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String BASE = "/orders/catalog";
    private static final String GOODS = "{\"spuName\":\"Lunch\",\"skuCode\":\"S1\",\"skuName\":\"Weekday\","
            + "\"salePriceCent\":1250,\"shopId\":7}";
    private static final String ORDER = "{\"shopId\":7,\"items\":[{\"skuCode\":\"S1\",\"quantity\":2}]}";
    private static final String PAYMENT = "{\"paidAmountCent\":2500}";
    private final String writer = UUID.randomUUID().toString();
    private final String reader = UUID.randomUUID().toString();
    private final AtomicInteger payments = new AtomicInteger();

    @Subscribe
    public void paid(TradeOrderPaymentConfirmed event) {
        payments.incrementAndGet();
    }

    private Javalin start(String mode) {
        return start(mode, "mybatis");
    }

    private Javalin start(String mode, String engine) {
        Map<String, String> env = Map.of("CATALOG_STORE", engine, "CATALOG_JDBC_URL", MYSQL.getJdbcUrl(),
                "CATALOG_DB_USER", MYSQL.getUsername(), "CATALOG_DB_PASSWORD", MYSQL.getPassword(),
                "CATALOG_WRITER_PASSWORD", writer, "CATALOG_READER_PASSWORD", reader);
        return CatalogApplication.start(new String[]{mode, "0"}, env, bus -> bus.register(this),
                "r2dbc".equals(engine) ? R2dbcTradeSession::open : null);
    }

    @Test
    void plainTradeRollsBackDuplicateSkuAndPreservesPricesAndState() throws Exception {
        Map<String, String> tenant = Map.of("X-Tenant-Id", "plain");
        Javalin app = start("plain");
        try {
            call(app, "GET", "/health/readiness", Map.of(), "", 200);
            call(app, "POST", BASE + "/goods/G1", Map.of(), GOODS, 400);
            call(app, "POST", BASE + "/goods/G1", tenant, "{", 400);
            call(app, "POST", BASE + "/goods/G1", tenant, GOODS, 201);
            // SPU 先落库、SKU 唯一键冲突，随后必须看不到半成品 SPU。
            call(app, "POST", BASE + "/goods/G2", tenant, GOODS, 409);
            call(app, "GET", BASE + "/goods/G2", tenant, "", 404);
            call(app, "GET", BASE + "/goods/G1", Map.of("X-Tenant-Id", "other"), "", 404);
            call(app, "POST", BASE + "/orders/T1", tenant, ORDER.replace(":7", ":8"), 404);
            call(app, "GET", BASE + "/orders/T1", tenant, "", 404);
            JsonNode placed = call(app, "POST", BASE + "/orders/T1", tenant, ORDER, 201);
            assertThat(placed.path("grossAmountCent").asLong()).isEqualTo(2500);
            assertThat(placed.at("/items/0/unitPriceCent").asLong()).isEqualTo(1250);
            call(app, "POST", BASE + "/orders/T1", tenant, ORDER, 409);
            call(app, "POST", BASE + "/orders/T1/payment", tenant, PAYMENT, 400);
            confirmTwice(app, tenant);
            JsonNode fulfilled = call(app, "POST", BASE + "/orders/T1/fulfill", tenant, "", 200);
            assertThat(fulfilled.path("fulfillmentState").asText()).isEqualTo("FULFILLED");
            call(app, "POST", BASE + "/orders/T1/cancel", tenant, "", 409);
            call(app, "POST", BASE + "/orders/T2", tenant, ORDER, 201);
            JsonNode cancelled = call(app, "POST", BASE + "/orders/T2/cancel", tenant, "", 200);
            assertThat(cancelled.path("orderState").asText()).isEqualTo("CANCELLED");
        } finally {
            app.stop();
        }
        Javalin restarted = start("plain");
        try {
            JsonNode order = call(restarted, "GET", BASE + "/orders/T1", tenant, "", 200);
            assertThat(order.path("paidAmountCent").asLong()).isEqualTo(2500);
        } finally {
            restarted.stop();
        }
    }

    @Test
    void cqrsReadsOnlyExplicitlyProjectedOrdersAndRebuildsAfterRestart() throws Exception {
        Map<String, String> tenant = Map.of("X-Tenant-Id", "cqrs");
        String projection = BASE + "/projections/orders/T1";
        Javalin app = start("cqrs");
        try {
            call(app, "POST", BASE + "/goods/G1", tenant, GOODS, 201);
            call(app, "POST", BASE + "/orders/T1", tenant, ORDER, 201);
            call(app, "GET", BASE + "/orders/T1", tenant, "", 404);
            call(app, "POST", projection, tenant, "", 200);
            confirmTwice(app, tenant);
            assertThat(call(app, "GET", BASE + "/orders/T1", tenant, "", 200).path("orderState").asText())
                    .isEqualTo("AWAITING_PAYMENT");
            call(app, "POST", projection, tenant, "", 200);
            assertThat(call(app, "GET", BASE + "/orders/T1", tenant, "", 200).path("orderState").asText())
                    .isEqualTo("CONFIRMED");
            call(app, "GET", BASE + "/orders/T1", Map.of("X-Tenant-Id", "other"), "", 404);
        } finally {
            app.stop();
        }
        Javalin restarted = start("cqrs");
        try {
            call(restarted, "GET", BASE + "/orders/T1", tenant, "", 404);
            call(restarted, "POST", projection, tenant, "", 200);
            assertThat(call(restarted, "GET", BASE + "/orders/T1", tenant, "", 200)
                    .path("paidAmountCent").asLong()).isEqualTo(2500);
        } finally {
            restarted.stop();
        }
    }

    private void confirmTwice(Javalin app, Map<String, String> tenant) throws IOException {
        Map<String, String> headers = new HashMap<>(tenant);
        headers.put("Idempotency-Key", "repeat-payment");
        for (int index = 0; index < 2; index++) {
            JsonNode paid = call(app, "POST", BASE + "/orders/T1/payment", headers, PAYMENT, 200);
            assertThat(paid.path("orderState").asText()).isEqualTo("CONFIRMED");
        }
        assertThat(payments).hasValue(1);
    }

    @Test
    void databaseReadinessFollowsActualConnectionsAndCloseIsIdempotent() {
        CatalogPool pool = new CatalogPool(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
        assertThat(pool.readiness().ready()).isFalse();
        pool.start();
        try {
            assertThat(pool.readiness().ready()).isTrue();
            pool.dataSource().close();
            assertThat(pool.readiness().ready()).isFalse();
        } finally {
            pool.close();
            pool.close();
        }
        assertThat(pool.readiness().ready()).isFalse();
    }

    @Test
    void failedAuthenticationBootstrapMustRestoreThePreviousProvider() {
        SubjectProvider previous = SubjectKit.subjectProvider;
        Map<String, String> env = Map.of("CATALOG_JDBC_URL", MYSQL.getJdbcUrl(),
                "CATALOG_DB_USER", MYSQL.getUsername(), "CATALOG_DB_PASSWORD", MYSQL.getPassword(),
                "CATALOG_WRITER_PASSWORD", writer, "CATALOG_READER_PASSWORD", reader);
        try {
            assertThatThrownBy(() -> CatalogApplication.start(new String[]{"shiro", "0"}, env, bus -> {
                throw new IllegalStateException("subscriber failed");
            })).hasMessageContaining("subscriber failed");
            assertThat(SubjectKit.subjectProvider).isSameAs(previous);
        } finally {
            SubjectKit.register(previous);
        }
    }

    @Test
    void saTokenUsesItsOwnSessionAndTrustedTenant() throws Exception {
        authenticatedTrade("satoken");
    }

    @Test
    void shiroUsesItsOwnSessionAndTrustedTenant() throws Exception {
        authenticatedTrade("shiro");
    }

    private void authenticatedTrade(String mode) throws Exception {
        SubjectProvider previous = SubjectKit.subjectProvider;
        Javalin app = start(mode);
        try {
            String goods = BASE + "/goods/" + mode;
            call(app, "GET", goods, Map.of(), "", 401);
            call(app, "POST", "/auth/login", Map.of(), credentials("writer", reader), 401);
            Map<String, String> token = login(app, "writer", writer);
            Map<String, String> other = login(app, "reader", reader);
            assertThat(call(app, "GET", "/auth/me", token, "", 200).path("tenantId").asText()).isEqualTo("north");
            call(app, "POST", goods, token, GOODS.replace("S1", mode), 201);
            call(app, "GET", goods, token, "", 200);
            call(app, "POST", BASE + "/orders/" + mode, token, ORDER.replace("S1", mode), 201);
            call(app, "GET", goods, other, "", 404);
            call(app, "POST", goods, other, GOODS, 403);
            Map<String, String> forged = new HashMap<>(other);
            forged.put("X-Tenant-Id", "north");
            call(app, "GET", goods, forged, "", 403);
            call(app, "GET", BASE + "/goods", forged, "", 403);
            call(app, "GET", BASE + "/orders", Map.of(), "", 401);
            call(app, "PUT", goods + "/skus/prices", other, "{}", 403);
            call(app, "DELETE", goods, other, "", 403);
            assertThat(call(app, "GET", BASE + "/goods", other, "", 200).path("total").asInt()).isZero();
            assertThat(call(app, "GET", goods + "/skus/" + mode + "/stock", token, "", 200)
                    .path("occupied").asLong()).isEqualTo(2);
            call(app, "GET", goods, Map.of(), "", 401);
            call(app, "POST", "/auth/logout", token, "", 204);
            call(app, "GET", goods, token, "", 401);
            call(app, "GET", "/auth/me", other, "", 200);
        } finally {
            app.stop();
        }
        assertThat(SubjectKit.subjectProvider).isSameAs(previous);
    }

    private String credentials(String username, String password) throws IOException {
        return JSON.writeValueAsString(Map.of("username", username, "password", password));
    }

    private Map<String, String> login(Javalin app, String name, String password) throws IOException {
        String token = call(app, "POST", "/auth/login", Map.of(), credentials(name, password), 200)
                .path("token").asText();
        assertThat(token).isNotBlank();
        return Map.of("catalog-token", "Bearer " + token);
    }

    private JsonNode call(Javalin app, String method, String path, Map<String, String> headers,
                          String body, int expected) throws IOException {
        return call(app.port(), method, path, headers, body, expected);
    }

    private static JsonNode call(int port, String method, String path, Map<String, String> headers,
                                 String body, int expected) throws IOException {
        SampleHttpTransport.Response reply = SampleHttpTransport.request("http://127.0.0.1:" + port + path,
                method, headers, Map.of(), body);
        assertThat(reply.statusCode()).as("%s %s", method, path).isEqualTo(expected);
        return JSON.readTree(reply.body());
    }

    @Test
    void mybatisManagesTheCatalogInOneTransaction() throws Exception {
        management("mybatis");
    }

    @Test
    void r2dbcManagesTheCatalogInOneTransaction() throws Exception {
        management("r2dbc");
    }

    @Test
    void cancellingR2dbcRollsBackAndReleasesTheRowLock() throws Exception {
        Javalin app = start("plain", "r2dbc");
        String goods = BASE + "/goods/CANCEL";
        Map<String, String> tenant = Map.of("X-Tenant-Id", "cancelled");
        try {
            R2dbcTradeSession store = R2dbcTradeSession.open(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
            call(app, "POST", goods, tenant, GOODS, 201);
            CompletableFuture<Integer> updated = new CompletableFuture<>();
            CompletableFuture<Integer> pending = store.execute("cancelled", (products, orders) ->
                    products.lockByCode("CANCEL").flatMap(product -> products.replace(product.rename("Uncommitted")))
                            .flatMap(saved -> {
                                updated.complete("Uncommitted".equals(saved.getSpuName()) ? 1 : 0);
                                return Mono.<Integer>never();
                            })).toFuture();
            assertThat(updated.get(6, TimeUnit.SECONDS)).isEqualTo(1);
            assertThat(pending.cancel(true)).isTrue();
            String name = store.execute("cancelled", (products, orders) ->
                    products.lockByCode("CANCEL").map(product -> product.getSpuName())).toFuture().get(6, TimeUnit.SECONDS);
            assertThat(name).isEqualTo("Lunch");
        } finally {
            app.stop();
        }
    }

    private void management(String engine) throws Exception {
        Javalin app = start("plain", engine);
        try {
            CatalogScenarios.verifyManagement(app.port(), engine);
        } finally {
            app.stop();
        }
    }
}
