package io.ddd4j.javalin.sample.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.eventbus.Subscribe;
import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.core.util.SubjectKit;
import io.ddd4j.sample.order.domain.event.TradeOrderPaymentConfirmed;
import io.ddd4j.sample.order.testkit.SampleHttpTransport;
import io.javalin.Javalin;
import reactor.core.publisher.Mono;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.Map;
import java.util.UUID;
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
        return start(mode, "jpa");
    }

    private Javalin start(String mode, String engine) {
        Map<String, String> env = Map.of("CATALOG_STORE", engine, "CATALOG_JDBC_URL", MYSQL.getJdbcUrl(),
                "CATALOG_DB_USER", MYSQL.getUsername(), "CATALOG_DB_PASSWORD", MYSQL.getPassword(),
                "CATALOG_WRITER_PASSWORD", writer, "CATALOG_READER_PASSWORD", reader);
        return CatalogApplication.start(new String[]{mode, "0"}, env, bus -> bus.register(this));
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
    void jpaManagesTheCatalogInOneTransaction() throws Exception {
        management("jpa");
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
        try (R2dbcCatalogStore store = new R2dbcCatalogStore(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())) {
            call(app, "POST", goods, tenant, GOODS, 201);
            CompletableFuture<Integer> updated = new CompletableFuture<>();
            CompletableFuture<Integer> pending = store.execute(sql -> sql.change(
                    "UPDATE goods_spu SET spu_name=? WHERE tenant_id=? AND spu_code=?",
                    "Uncommitted", "cancelled", "CANCEL").flatMap(count -> {
                updated.complete(count);
                return Mono.<Integer>never();
            })).toFuture();
            assertThat(updated.get(6, TimeUnit.SECONDS)).isEqualTo(1);
            assertThat(pending.cancel(true)).isTrue();
            String name = store.execute(sql -> sql.query(
                    "SELECT spu_name FROM goods_spu WHERE tenant_id=? AND spu_code=? FOR UPDATE",
                    "cancelled", "CANCEL").map(rows -> rows.get(0)[0].toString())).toFuture().get(6, TimeUnit.SECONDS);
            assertThat(name).isEqualTo("Lunch");
        } finally {
            app.stop();
        }
    }

    private void management(String engine) throws Exception {
        Javalin app = start("plain", engine);
        try {
            verifyManagement(app.port(), engine);
        } finally {
            app.stop();
        }
    }

    static void verifyManagement(int port, String engine) throws Exception {
        Map<String, String> tenant = Map.of("X-Tenant-Id", engine);
        String goods = BASE + "/goods";
        String product = goods + "/LUNCH";
        String prices = product + "/skus/prices";
        String stock = product + "/skus/S1/stock";
        String orders = BASE + "/orders";
        call(port, "GET", "/health/readiness", tenant, "", 200);
        call(port, "POST", product, tenant, GOODS, 201);
        call(port, "POST", goods + "/TEA", tenant, GOODS.replace("S1", "S3"), 201);
        call(port, "POST", product + "/skus", tenant,
                "{\"skus\":[{\"skuCode\":\"S2\",\"skuName\":\"Weekend\",\"salePriceCent\":900}]}", 200);
        call(port, "GET", goods + "?size=101", tenant, "", 400);
        call(port, "GET", orders + "?page=0", tenant, "", 400);
        call(port, "GET", goods + "?size=1&size=2", tenant, "", 400);
        call(port, "PUT", product, tenant, "{\"spuName\":\"x\",\"tenantId\":\"wrong\"}", 400);
        JsonNode page = call(port, "GET", goods + "?name=Lunch&page=1&size=1", tenant, "", 200);
        assertThat(page.path("total").asInt()).isEqualTo(2);
        assertThat(page.at("/records/0/spuCode").asText()).isEqualTo("TEA");
        assertThat(call(port, "GET", goods + "?page=2&size=1", tenant, "", 200)
                .at("/records/0/skus").size()).isEqualTo(2);
        assertThat(call(port, "GET", goods, tenant, "", 200).path("size").asInt()).isEqualTo(20);
        call(port, "GET", goods + "?page=2147483647&size=2", tenant, "", 400);
        call(port, "POST", goods + "/query/batch", tenant, "[]", 400);
        assertThat(call(port, "POST", goods + "/query/batch", tenant, "[\"LUNCH\",\"TEA\"]", 200)
                .size()).isEqualTo(2);
        call(port, "PUT", prices, tenant, "{\"prices\":{\"S1\":1,\"S1\":2}}", 400);
        call(port, "PUT", prices, tenant, "{\"prices\":{\"S1\":-1}}", 400);
        call(port, "POST", product + "/skus", tenant,
                "{\"skus\":[{\"skuCode\":\"S1\",\"skuName\":\"Duplicate\",\"salePriceCent\":1}]}", 409);
        call(port, "PUT", product, tenant, "{\"spuName\":\"Set\"}", 200);
        call(port, "POST", orders + "/BEFORE", tenant, ORDER, 201);
        call(port, "PUT", prices, tenant, "{\"prices\":{\"S1\":1600,\"S3\":500}}", 404);
        call(port, "PUT", prices, tenant, "{\"prices\":{\"S1\":1.3}}", 400);
        assertThat(call(port, "GET", product, tenant, "", 200).at("/skus/0/salePriceCent").asLong())
                .isEqualTo(1250);
        JsonNode changed = call(port, "PUT", prices, tenant, "{\"prices\":{\"S1\":1600,\"S2\":800}}", 200);
        assertThat(changed.at("/skus/1/salePriceCent").asLong()).isEqualTo(800);
        assertThat(call(port, "GET", orders + "/BEFORE", tenant, "", 200)
                .at("/items/0/unitPriceCent").asLong()).isEqualTo(1250);
        call(port, "PUT", product + "/sale", tenant, "{\"onSale\":false}", 200);
        call(port, "POST", orders + "/OFF", tenant, ORDER, 404);
        call(port, "PUT", product + "/sale", tenant, "{\"onSale\":true}", 200);
        call(port, "PUT", stock, tenant, "{\"stockMode\":\"LIMITED\",\"stockLimit\":1}", 409);
        call(port, "PUT", stock, tenant, "{\"stockMode\":\"LIMITED\",\"stockLimit\":4}", 200);
        call(port, "PUT", stock, Map.of("X-Tenant-Id", "unrelated"),
                "{\"stockMode\":\"UNLIMITED\"}", 404);
        assertThat(call(port, "GET", stock, tenant, "", 200).path("available").asLong()).isEqualTo(2);
        call(port, "POST", orders + "/BEFORE", tenant, ORDER, 409);
        call(port, "POST", orders + "/TOO-MANY", tenant,
                ORDER.replace("2}", "3}"), 409);
        call(port, "GET", orders + "/TOO-MANY", tenant, "", 404);
        call(port, "PUT", stock, tenant, "{\"stockMode\":\"UNLIMITED\",\"stockLimit\":1}", 400);
        call(port, "PUT", stock, tenant, "{\"stockMode\":\"UNSET\"}", 200);
        call(port, "POST", orders + "/UNSET", tenant, ORDER, 404);
        call(port, "PUT", stock, tenant, "{\"stockMode\":\"LIMITED\",\"stockLimit\":4}", 200);
        concurrentOrders(port, orders, tenant);
        assertThat(call(port, "GET", stock, tenant, "", 200).path("available").asLong(-1)).isZero();
        JsonNode result = call(port, "GET", orders + "?state=AWAITING_PAYMENT", tenant, "", 200);
        assertThat(result.path("total").asLong()).isEqualTo(2);
        assertThat(result.at("/records/0/items/0/quantity").asLong()).isEqualTo(2);
        call(port, "POST", orders + "/BEFORE/cancel", tenant, "", 200);
        assertThat(call(port, "GET", stock, tenant, "", 200).path("available").asLong()).isEqualTo(2);
        JsonNode after = call(port, "POST", orders + "/AFTER", tenant, ORDER, 201);
        assertThat(after.path("grossAmountCent").asLong()).isEqualTo(3200);
        call(port, "DELETE", product + "/skus/S2", tenant, "", 200);
        call(port, "DELETE", product + "/skus/S1", tenant, "", 400);
        assertThat(call(port, "DELETE", product, tenant, "", 200).asBoolean()).isTrue();
        call(port, "GET", product, tenant, "", 404);
        call(port, "GET", orders + "/BEFORE", tenant, "", 200);
    }

    private static void concurrentOrders(int port, String orders, Map<String, String> tenant) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CyclicBarrier start = new CyclicBarrier(2);
        try {
            List<Future<Integer>> responses = new ArrayList<>();
            for (String code : List.of("RACE1", "RACE2")) {
                responses.add(executor.submit(() -> {
                    start.await(10, TimeUnit.SECONDS);
                    return SampleHttpTransport.request("http://127.0.0.1:" + port + orders + "/" + code,
                            "POST", tenant, Map.of(), ORDER).statusCode();
                }));
            }
            assertThat(List.of(responses.get(0).get(15, TimeUnit.SECONDS), responses.get(1).get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
        } finally {
            executor.shutdownNow();
        }
    }
}
