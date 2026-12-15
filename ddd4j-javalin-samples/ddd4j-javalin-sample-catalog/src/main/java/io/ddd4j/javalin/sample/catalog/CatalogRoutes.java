package io.ddd4j.javalin.sample.catalog;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.ddd4j.sample.order.adapter.http.CatalogCqrs;
import io.ddd4j.sample.order.adapter.http.CatalogEndpoints;
import io.ddd4j.sample.order.adapter.http.Reply;
import io.ddd4j.sample.order.domain.exception.TradeOrderStateConflict;
import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import io.javalin.http.Handler;
import io.javalin.router.JavalinDefaultRoutingApi;
import io.r2dbc.spi.R2dbcException;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeoutException;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.regex.Pattern;

/** 统一校验租户与权限。交易使用上游端点，维护请求在所选存储中执行。 */
@Slf4j
final class CatalogRoutes {
    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private static final String ROOT = "/orders/catalog";
    private static final String GOODS = ROOT + "/goods/{code}";
    private static final String ORDERS = ROOT + "/orders/{code}";
    private static final Pattern TENANT = Pattern.compile("[A-Za-z0-9_-]{1,32}");
    private final CatalogEndpoints catalog;
    private final CatalogAuthentication auth;
    private final CatalogStore store;

    CatalogRoutes(CatalogEndpoints catalog, CatalogAuthentication auth, CatalogStore store) {
        this.catalog = catalog;
        this.auth = auth;
        this.store = store;
    }

    void register(JavalinConfig config) {
        if (Objects.nonNull(auth)) {
            auth.register(config);
        }
        config.router.mount(this::registerHttp);
    }

    private void registerHttp(JavalinDefaultRoutingApi<?> routes) {
        routes.post(GOODS, trade(true, (tenant, ctx) ->
                catalog.createGoods(tenant, ctx.pathParam("code"), ctx.body())));
        routes.get(GOODS, trade(false, (tenant, ctx) -> catalog.goods(tenant, ctx.pathParam("code"))));
        routes.post(ORDERS, trade(true, (tenant, ctx) ->
                catalog.placeOrder(tenant, ctx.pathParam("code"), ctx.body())));
        routes.get(ORDERS, trade(false, (tenant, ctx) -> catalog.order(tenant, ctx.pathParam("code"))));
        routes.post(ORDERS + "/payment", trade(true, (tenant, ctx) ->
                catalog.confirmPayment(ctx.header("Idempotency-Key"), tenant, ctx.pathParam("code"), ctx.body())));
        routes.post(ORDERS + "/cancel", trade(true, (tenant, ctx) ->
                catalog.cancelOrder(tenant, ctx.pathParam("code"))));
        routes.post(ORDERS + "/fulfill", trade(true, (tenant, ctx) ->
                catalog.fulfillOrder(tenant, ctx.pathParam("code"))));
        if (catalog instanceof CatalogCqrs) {
            CatalogCqrs cqrs = (CatalogCqrs) catalog;
            routes.post(ROOT + "/projections/orders/{code}", trade(true, (tenant, ctx) ->
                    cqrs.project(tenant, ctx.pathParam("code"))));
        }
        routes.get(ROOT + "/goods", management(false, (tenant, ctx) -> page(tenant, ctx, false)));
        routes.get(ROOT + "/orders", management(false, (tenant, ctx) -> page(tenant, ctx, true)));
        routes.post(ROOT + "/goods/query/batch", management(false, (tenant, ctx) -> {
            JsonNode batch = body(ctx);
            CatalogMaintenance.check(batch.isArray() && batch.size() > 0 && batch.size() <= 100);
            List<String> codes = new ArrayList<>();
            batch.forEach(code -> codes.add(CatalogMaintenance.text(code.textValue(), 64)));
            return store.execute(sql -> CatalogPages.batch(sql, tenant, codes));
        }));
        routes.put(GOODS, edit(CatalogMaintenance::rename));
        routes.put(GOODS + "/sale", edit(CatalogMaintenance::sale));
        routes.post(GOODS + "/skus", edit(CatalogMaintenance::add));
        routes.put(GOODS + "/skus/prices", edit(CatalogMaintenance::prices));
        routes.delete(GOODS, management(true, (tenant, ctx) -> product(tenant, ctx, CatalogMaintenance::delete).thenReturn(true)));
        String sku = GOODS + "/skus/{sku}";
        routes.delete(sku, management(true, (tenant, ctx) -> {
            String code = ctx.pathParam("sku");
            return product(tenant, ctx, goods -> goods.updated(goods.remove(code)));
        }));
        routes.get(sku + "/stock", stock(false));
        routes.put(sku + "/stock", stock(true));
    }

    private Handler stock(boolean write) {
        return management(write, (tenant, ctx) -> {
            String code = ctx.pathParam("sku");
            JsonNode request = write ? body(ctx) : null;
            return product(tenant, ctx, goods -> goods.stock(code, request));
        });
    }

    private Handler edit(BiFunction<CatalogMaintenance, JsonNode, Mono<Integer>> command) {
        return management(true, (tenant, ctx) -> {
            JsonNode request = body(ctx);
            CatalogMaintenance.check(request.isObject() && request.size() == 1);
            return product(tenant, ctx, goods -> goods.updated(command.apply(goods, request)));
        });
    }

    private <T> Mono<T> product(String tenant, Context ctx, Function<CatalogMaintenance, Mono<T>> action) {
        String code = ctx.pathParam("code");
        return store.execute(sql -> CatalogMaintenance.open(sql, tenant, code).flatMap(action));
    }

    private Mono<?> page(String tenant, Context ctx, boolean orders) {
        int page = Integer.parseInt(parameter(ctx, "page", "1"));
        int size = Integer.parseInt(parameter(ctx, "size", "20"));
        String filter = parameter(ctx, orders ? "state" : "name", "");
        CatalogMaintenance.check(page > 0 && size >= 1 && size <= 100
                && (page - 1L) * size <= Integer.MAX_VALUE && filter.length() <= (orders ? 20 : 256));
        return store.execute(sql -> CatalogPages.page(sql, tenant, orders, filter.isBlank() ? "" : filter, page, size));
    }

    private static String parameter(Context ctx, String key, String fallback) {
        List<String> values = ctx.queryParams(key);
        CatalogMaintenance.check(values.size() <= 1);
        return values.isEmpty() ? fallback : values.get(0);
    }

    private static JsonNode body(Context ctx) {
        try {
            JsonNode json = JSON.readTree(ctx.body());
            CatalogMaintenance.check(Objects.nonNull(json));
            return json;
        } catch (JsonProcessingException failure) {
            throw new IllegalArgumentException("请求必须提供有效 JSON", failure);
        }
    }

    private Handler management(boolean write, BiFunction<String, Context, Mono<?>> action) {
        return access(write, (tenant, ctx) -> {
            // 在鉴权线程读取不可变输入，只将租户和参数交给连接。错误转换位于事务外侧。
            Mono<?> result;
            try {
                result = action.apply(tenant, ctx);
            } catch (IllegalArgumentException invalid) {
                failure(ctx, invalid);
                return;
            }
            ctx.future(() -> result.map(ctx::json)
                    .onErrorResume(error -> Mono.just(failure(ctx, error))).toFuture());
        });
    }

    private static Context failure(Context ctx, Throwable failure) {
        for (Throwable cause = failure; Objects.nonNull(cause); cause = cause.getCause()) {
            if (cause instanceof TimeoutException || cause instanceof RejectedExecutionException) {
                return ctx.status(503).json(Map.of("error", "商品服务繁忙"));
            }
            if (cause instanceof NoSuchElementException) {
                return ctx.status(404).json(Map.of("error", "商品或规格不存在"));
            }
            if (cause instanceof TradeOrderStateConflict) {
                return ctx.status(409).json(Map.of("error", cause.getMessage()));
            }
            if (cause instanceof SQLException || cause instanceof R2dbcException) {
                int code = cause instanceof SQLException ? ((SQLException) cause).getErrorCode()
                        : ((R2dbcException) cause).getErrorCode();
                if (code == 1062 || code == 1213 || code == 1205) {
                    return ctx.status(409).json(Map.of("error", "编码重复或商品正被修改"));
                }
                break;
            }
            if (cause instanceof IllegalArgumentException) {
                return ctx.status(400).json(Map.of("error", "商品管理参数无效"));
            }
        }
        log.error("商品管理事务失败，异常类型为 {}", failure.getClass().getName());
        return ctx.status(500).json(Map.of("error", "商品管理操作失败"));
    }

    private Handler trade(boolean write, BiFunction<String, Context, Reply> action) {
        return access(write, (tenant, ctx) -> respond(ctx, action.apply(tenant, ctx)));
    }

    private Handler access(boolean write, BiConsumer<String, Context> action) {
        if (Objects.nonNull(auth)) {
            return auth.protectedRoute(write ? CatalogAccounts.WRITE : CatalogAccounts.READ, action);
        }
        return ctx -> {
            List<String> values = Collections.list(ctx.req().getHeaders("X-Tenant-Id"));
            if (values.size() != 1 || !TENANT.matcher(values.get(0)).matches()) {
                ctx.status(400).json(Map.of("error", "请提供唯一有效的 X-Tenant-Id"));
                return;
            }
            action.accept(values.get(0), ctx);
        };
    }

    private static void respond(Context context, Reply result) {
        context.status(result.getStatus()).contentType("application/json").result(result.getBody());
    }
}
