package io.ddd4j.javalin.sample.testkit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.testcontainers.containers.MySQLContainer;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** 独立启动运行包，共用同一套端到端交易断言。 */
public final class CatalogScenarios {
    private CatalogScenarios() {
    }

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String BASE = "/orders/catalog";
    private static final String GOODS = "{\"spuName\":\"Lunch\",\"skuCode\":\"S1\",\"skuName\":\"Weekday\","
            + "\"salePriceCent\":1250,\"shopId\":7}";
    private static final String ORDER = "{\"shopId\":7,\"items\":[{\"skuCode\":\"S1\",\"quantity\":2}]}";
    private static final String PAYMENT = "{\"paidAmountCent\":2500}";
    private static final Pattern START = Pattern.compile("ddd4j-javalin started on http://127\\.0\\.0\\.1:(\\d+)");


    /**
     * 使用运行包启动独立 JVM。测试依赖不会进入被测类路径。
     * @param mode 业务入口
     * @param engine 业务持久化实现
     * @param entry 启动类，增强模式使用 Quarkus 可执行包
     * @throws Exception 构建产物、启动或业务断言失败
     */
    public static void run(String mode, String engine, String entry) throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        ProcessBuilder launcher = "panache".equals(engine)
                ? new ProcessBuilder(java, "-jar", "target/quarkus-app/quarkus-run.jar")
                : new ProcessBuilder(java, "-cp", "target/classes" + File.pathSeparator + "target/lib/*", entry);
        Path log = Path.of("target", "catalog-host.log");
        String writer = UUID.randomUUID().toString();
        String reader = UUID.randomUUID().toString();
        try (MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0.36")
                .withDatabaseName("ddd4j_catalog").withTmpFs(Map.of("/var/lib/mysql", "rw,size=768m"))) {
            mysql.start();
            launcher.redirectErrorStream(true).redirectOutput(log.toFile());
            launcher.environment().remove("CATALOG_MODE");
            launcher.environment().putAll(Map.of("CATALOG_STORE", engine, "CATALOG_JDBC_URL", mysql.getJdbcUrl(),
                    "CATALOG_DB_USER", mysql.getUsername(), "CATALOG_DB_PASSWORD", mysql.getPassword(),
                    "CATALOG_WRITER_PASSWORD", writer, "CATALOG_READER_PASSWORD", reader, "CATALOG_PORT", "0"));
            Process process = launcher.start();
            try {
                int port = awaitPort(process, log);
                if ("plain".equals(mode)) {
                    verifyManagement(port, engine);
                } else {
                    verifyMode(port, mode, writer, reader);
                }
            } finally {
                process.destroy();
                if (!process.waitFor(20, TimeUnit.SECONDS)) {
                    process.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
                }
            }
        }
    }

    private static void verifyMode(int port, String mode, String writer, String reader) throws Exception {
        String goods = BASE + "/goods/G1";
        String order = BASE + "/orders/O1";
        Map<String, String> headers;
        if ("cqrs".equals(mode)) {
            headers = Map.of("X-Tenant-Id", "cqrs");
        } else {
            call(port, "GET", goods, Map.of(), "", 401);
            headers = login(port, "writer", writer);
            call(port, "POST", goods, login(port, "reader", reader), GOODS, 403);
        }
        call(port, "POST", goods, headers, GOODS, 201);
        call(port, "POST", order, headers, ORDER, 201);
        if ("cqrs".equals(mode)) {
            call(port, "GET", order, headers, "", 404);
            call(port, "POST", BASE + "/projections/orders/O1", headers, "", 200);
        }
        assertThat(call(port, "GET", order, headers, "", 200).path("grossAmountCent").asLong()).isEqualTo(2500);
        Map<String, String> key = new HashMap<>(headers);
        key.put("Idempotency-Key", "O1");
        call(port, "POST", order + "/payment", key, PAYMENT, 200);
        if (!"cqrs".equals(mode)) {
            call(port, "POST", "/auth/logout", headers, "", 204);
            call(port, "GET", goods, headers, "", 401);
        }
    }

    private static Map<String, String> login(int port, String user, String password) throws IOException {
        String body = JSON.writeValueAsString(Map.of("username", user, "password", password));
        String token = call(port, "POST", "/auth/login", Map.of(), body, 200).path("token").asText();
        assertThat(token).isNotBlank();
        return Map.of("catalog-token", "Bearer " + token);
    }

    private static int awaitPort(Process process, Path log) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (process.isAlive() && System.nanoTime() < deadline) {
            Matcher match = START.matcher(Files.readString(log));
            if (match.find()) {
                return Integer.parseInt(match.group(1));
            }
            TimeUnit.MILLISECONDS.sleep(200);
        }
        throw new IllegalStateException("应用未就绪，请检查 target/catalog-host.log 及数据库连通性");
    }

    private static JsonNode call(int port, String method, String path, Map<String, String> headers,
                                 String body, int expected) throws IOException {
        SampleHttpTransport.Response reply = SampleHttpTransport.request("http://127.0.0.1:" + port + path,
                method, headers, Map.of(), body);
        assertThat(reply.statusCode()).as("%s %s", method, path).isEqualTo(expected);
        // 鉴权拒绝和 HTTP 参数错误可以是空响应或纯文本，成功的交易必须返回 JSON。
        return expected >= 400 || expected == 204 ? JSON.getNodeFactory().textNode(reply.body())
                : JSON.readTree(reply.body());
    }

    /**
     * 通过真实 HTTP 验证同一存储下的商品和订单、事务、库存与租户。
     * @param port 随机本地端口
     * @param engine 租户标识
     * @throws Exception 请求或并发校验失败
     */
    public static void verifyManagement(int port, String engine) throws Exception {
        Map<String, String> tenant = Map.of("X-Tenant-Id", engine);
        String goods = BASE + "/goods";
        String product = goods + "/LUNCH";
        String prices = product + "/skus/prices";
        String stock = product + "/skus/S1/stock";
        String orders = BASE + "/orders";
        call(port, "GET", "/health/readiness", tenant, "", 200);
        call(port, "POST", product, tenant, GOODS, 201);
        call(port, "POST", goods + "/INVALID", tenant, GOODS, 409);
        call(port, "GET", goods + "/INVALID", tenant, "", 404);
        call(port, "GET", product, Map.of("X-Tenant-Id", "other"), "", 404);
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
        String repeated = "{\"skuCode\":\"S4\",\"skuName\":\"Repeated\",\"salePriceCent\":1}";
        call(port, "POST", product + "/skus", tenant, "{\"skus\":[" + repeated + "," + repeated + "]}", 400);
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
        String duplicateLines = ORDER.replace("]}", ",{\"skuCode\":\"S1\",\"quantity\":1}]}");
        call(port, "POST", orders + "/DUP-LINES", tenant, duplicateLines, 409);
        call(port, "GET", orders + "/DUP-LINES", tenant, "", 404);
        concurrentOrders(port, orders, tenant);
        assertThat(call(port, "GET", stock, tenant, "", 200).path("available").asLong(-1)).isZero();
        JsonNode result = call(port, "GET", orders + "?state=AWAITING_PAYMENT", tenant, "", 200);
        assertThat(result.path("total").asLong()).isEqualTo(2);
        assertThat(result.at("/records/0/items/0/quantity").asLong()).isEqualTo(2);
        call(port, "POST", orders + "/BEFORE/cancel", tenant, "", 200);
        assertThat(call(port, "GET", stock, tenant, "", 200).path("available").asLong()).isEqualTo(2);
        JsonNode after = call(port, "POST", orders + "/AFTER", tenant, ORDER, 201);
        assertThat(after.path("grossAmountCent").asLong()).isEqualTo(3200);
        Map<String, String> payment = new HashMap<>(tenant);
        payment.put("Idempotency-Key", "pay-AFTER");
        String pay = orders + "/AFTER/payment";
        String amount = PAYMENT.replace("2500", "3200");
        call(port, "POST", pay, tenant, amount, 400);
        call(port, "POST", pay, payment, PAYMENT, 409);
        JsonNode receipt = call(port, "POST", pay, payment, amount, 200);
        assertThat(receipt.path("orderState").asText()).isEqualTo("CONFIRMED");
        assertThat(call(port, "POST", pay, payment, amount, 200)).isEqualTo(receipt);
        assertThat(call(port, "POST", orders + "/AFTER/fulfill", tenant, "", 200)
                .path("fulfillmentState").asText()).isEqualTo("FULFILLED");
        assertThat(call(port, "POST", pay, payment, amount, 200)).isEqualTo(receipt);
        payment.put("Idempotency-Key", "changed");
        call(port, "POST", pay, payment, amount, 409);
        call(port, "POST", orders + "/AFTER/cancel", tenant, "", 409);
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
