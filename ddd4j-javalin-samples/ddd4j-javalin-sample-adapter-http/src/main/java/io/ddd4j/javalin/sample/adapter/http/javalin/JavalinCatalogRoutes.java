package io.ddd4j.javalin.sample.adapter.http.javalin;

import io.ddd4j.javalin.sample.adapter.http.endpoint.CatalogOperations;
import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import io.javalin.http.Handler;
import io.javalin.router.JavalinDefaultRoutingApi;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/**
 * 在鉴权回调内提取租户和不可变参数。同步、异步响应使用同一套路径与权限。
 * @param <R> 当前应用的端点返回类型
 */
public final class JavalinCatalogRoutes<R> {
    private static final String ROOT = "/orders/catalog";
    private static final String GOODS = ROOT + "/goods/{code}";
    private static final String ORDERS = ROOT + "/orders/{code}";

    private final CatalogOperations<R> catalog;
    private final BiFunction<Boolean, BiConsumer<String, Context>, Handler> access;
    private final BiConsumer<Context, R> send;
    private final BiFunction<String, String, R> project;

    /**
     * 装配交易路由。
     * @param catalog 应用端点
     * @param access 宿主提供的权限和租户解析器
     * @param send 写回同步结果或接管响应式订阅
     * @param project 仅在 CQRS 模式提供订单投影
     */
    public JavalinCatalogRoutes(CatalogOperations<R> catalog,
            BiFunction<Boolean, BiConsumer<String, Context>, Handler> access,
            BiConsumer<Context, R> send, BiFunction<String, String, R> project) {
        this.catalog = catalog;
        this.access = access;
        this.send = send;
        this.project = project;
    }

    /**
     * 向宿主注册商品、库存与订单路由。
     * @param config 当前 Javalin 服务配置
     */
    public void register(JavalinConfig config) {
        config.router.mount(this::registerHttp);
    }

    private void registerHttp(JavalinDefaultRoutingApi<?> routes) {
        routes.post(GOODS, route(true, (tenant, ctx) ->
                catalog.createGoods(tenant, ctx.pathParam("code"), ctx.body())));
        routes.get(GOODS, route(false, (tenant, ctx) -> catalog.goods(tenant, ctx.pathParam("code"))));
        routes.post(ORDERS, route(true, (tenant, ctx) ->
                catalog.placeOrder(tenant, ctx.pathParam("code"), ctx.body())));
        routes.get(ORDERS, route(false, (tenant, ctx) -> catalog.order(tenant, ctx.pathParam("code"))));
        routes.post(ORDERS + "/payment", route(true, (tenant, ctx) ->
                catalog.confirmPayment(ctx.header("Idempotency-Key"), tenant, ctx.pathParam("code"), ctx.body())));
        routes.post(ORDERS + "/cancel", route(true, (tenant, ctx) ->
                catalog.cancelOrder(tenant, ctx.pathParam("code"))));
        routes.post(ORDERS + "/fulfill", route(true, (tenant, ctx) ->
                catalog.fulfillOrder(tenant, ctx.pathParam("code"))));
        if (Objects.nonNull(project)) {
            routes.post(ROOT + "/projections/orders/{code}", route(true, (t, c) ->
                    project.apply(t, c.pathParam("code"))));
        }
        routes.get(ROOT + "/goods", route(false, (t, c) -> catalog.pageGoods(t,
                c.queryParam("name"), c.queryParam("page"), c.queryParam("size"))));
        routes.get(ROOT + "/orders", route(false, (t, c) -> catalog.pageOrders(t,
                c.queryParam("state"), c.queryParam("page"), c.queryParam("size"))));
        routes.post(ROOT + "/goods/query/batch", route(false, (t, c) -> catalog.batchGoods(t, c.body())));
        routes.put(GOODS, route(true, (t, c) -> catalog.rename(t, c.pathParam("code"), c.body())));
        routes.put(GOODS + "/sale", route(true, (t, c) -> catalog.changeSale(t, c.pathParam("code"), c.body())));
        routes.post(GOODS + "/skus", route(true, (t, c) -> catalog.addSkus(t, c.pathParam("code"), c.body())));
        routes.put(GOODS + "/skus/prices", route(true, (t, c) ->
                catalog.changePrices(t, c.pathParam("code"), c.body())));
        routes.delete(GOODS, route(true, (t, c) -> catalog.deleteGoods(t, c.pathParam("code"))));
        String sku = GOODS + "/skus/{sku}";
        routes.delete(sku, route(true, (t, c) -> catalog.removeSku(t, c.pathParam("code"), c.pathParam("sku"))));
        routes.get(sku + "/stock", route(false, (t, c) ->
                catalog.stock(t, c.pathParam("code"), c.pathParam("sku"), null)));
        routes.put(sku + "/stock", route(true, (t, c) ->
                catalog.stock(t, c.pathParam("code"), c.pathParam("sku"), c.body())));
    }

    private Handler route(boolean write, BiFunction<String, Context, R> action) {
        return access.apply(write, (tenant, ctx) -> {
            if (ctx.queryParamMap().values().stream().anyMatch(values -> values.size() != 1)) {
                ctx.status(400).result("查询参数不能重复");
                return;
            }
            send.accept(ctx, action.apply(tenant, ctx));
        });
    }
}
