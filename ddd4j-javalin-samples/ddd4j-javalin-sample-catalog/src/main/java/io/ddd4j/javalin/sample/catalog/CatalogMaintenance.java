package io.ddd4j.javalin.sample.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import io.ddd4j.javalin.sample.catalog.CatalogStore.Sql;
import io.ddd4j.kit.lang.StrKit;
import io.ddd4j.sample.order.domain.exception.TradeOrderStateConflict;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

/** 商品写入按租户和父记录串行，所有子操作都在同一物理事务内完成。 */
final class CatalogMaintenance {
    private static final String PARENT = " WHERE tenant_id=? AND id=? AND deleted=0";
    private static final String CHILDREN = " WHERE tenant_id=? AND spu_id=? AND deleted=0";
    private static final String CHILD = CHILDREN + " AND sku_code=?";
    private final Sql sql;
    private final String tenant;
    private final long id;
    private final String code;

    private CatalogMaintenance(Sql sql, String tenant, String code, long id) {
        this.sql = sql;
        this.tenant = tenant;
        this.id = id;
        this.code = code;
    }

    static Mono<CatalogMaintenance> open(Sql sql, String tenant, String code) {
        return sql.lockProduct(tenant, text(code, 64))
                .switchIfEmpty(Mono.error(NoSuchElementException::new))
                .map(id -> new CatalogMaintenance(sql, tenant, code, id));
    }

    Mono<Map<String, Object>> updated(Mono<Integer> command) {
        return command.then(CatalogPages.batch(sql, tenant, List.of(code)))
                .map(rows -> rows.stream().findFirst().orElseThrow(NoSuchElementException::new));
    }

    Mono<Integer> rename(JsonNode body) {
        return sql.change("UPDATE goods_spu SET spu_name=?" + PARENT, text(body.path("spuName").textValue(), 256),
                tenant, id);
    }

    Mono<Integer> sale(JsonNode body) {
        check(body.path("onSale").isBoolean());
        return sql.change("UPDATE goods_spu SET is_on_sale=?" + PARENT, body.get("onSale").booleanValue() ? 1 : 0,
                tenant, id);
    }

    Mono<Integer> delete() {
        return sql.change("UPDATE goods_sku SET deleted=1" + CHILDREN, tenant, id)
                .then(sql.change("UPDATE goods_spu SET deleted=1" + PARENT, tenant, id));
    }

    Mono<Integer> add(JsonNode body) {
        JsonNode skus = body.path("skus");
        check(skus.isArray() && skus.size() > 0 && skus.size() <= 100);
        skus.forEach(sku -> check(sku.isObject() && sku.size() == 3));
        return Flux.fromIterable(skus).concatMap(sku -> sql.change(
                "INSERT INTO goods_sku(tenant_id,spu_id,sku_code,sku_name,sale_price_cent,stock_mode) "
                        + "VALUES(?,?,?,?,?,'UNLIMITED')", tenant, id, text(sku.path("skuCode").textValue(), 64),
                text(sku.path("skuName").textValue(), 256), nonNegative(sku.path("salePriceCent"))))
                .reduce(0, Integer::sum);
    }

    Mono<Integer> remove(String code) {
        return sql.change("UPDATE goods_sku SET deleted=1" + CHILD, tenant, id, text(code, 64)).flatMap(changed -> {
            if (changed == 0) {
                throw new NoSuchElementException();
            }
            return sql.query("SELECT id FROM goods_sku" + CHILDREN + " LIMIT 1 FOR UPDATE", tenant, id)
                    .map(rows -> {
                        if (rows.isEmpty()) {
                            throw new IllegalArgumentException("商品必须保留至少一个规格");
                        }
                        return changed;
                    });
        });
    }

    Mono<Integer> prices(JsonNode body) {
        JsonNode prices = body.path("prices");
        check(prices.isObject() && prices.size() > 0 && prices.size() <= 100);
        List<String> codes = new ArrayList<>();
        prices.fieldNames().forEachRemaining(codes::add);
        return Flux.fromIterable(codes).concatMap(code -> {
            long price = nonNegative(prices.get(code));
            // 先按归属锁定，避免把重复设置同一价格时的零更新数误判为规格不存在。
            return sku(code).flatMap(row -> sql.change("UPDATE goods_sku SET sale_price_cent=?" + PARENT,
                    price, tenant, row[0]));
        }).reduce(0, Integer::sum);
    }

    private Mono<Object[]> sku(String code) {
        return sql.query("SELECT id,stock_mode,stock_limit FROM goods_sku" + CHILD + " FOR UPDATE",
                tenant, id, text(code, 64)).map(CatalogMaintenance::one);
    }

    Mono<Map<String, Object>> stock(String code, JsonNode settings) {
        return sku(code).flatMap(row -> sql.query("SELECT (" + StockTransactions.USED + ") AS occupied "
                + "FROM goods_sku s WHERE s.tenant_id=? AND s.id=?", tenant, row[0]).flatMap(rows -> {
            long used = number(one(rows)[0]);
            String mode = row[1].toString();
            Long limit = Objects.isNull(row[2]) ? null : number(row[2]);
            Mono<Integer> change = Mono.just(0);
            if (Objects.nonNull(settings)) {
                check(settings.isObject() && settings.size() == (settings.has("stockLimit") ? 2 : 1));
                mode = settings.path("stockMode").asText("");
                check(Set.of("LIMITED", "UNLIMITED", "UNSET").contains(mode));
                if ("LIMITED".equals(mode)) {
                    limit = nonNegative(settings.path("stockLimit"));
                    if (limit < used) {
                        throw new TradeOrderStateConflict("库存上限不能小于已占用数量");
                    }
                    change = sql.change("UPDATE goods_sku SET stock_mode=?,stock_limit=?" + PARENT,
                            mode, limit, tenant, row[0]);
                } else {
                    check(!settings.hasNonNull("stockLimit"));
                    limit = null;
                    change = sql.change("UPDATE goods_sku SET stock_mode=?,stock_limit=NULL" + PARENT,
                            mode, tenant, row[0]);
                }
            }
            Map<String, Object> values = new LinkedHashMap<>();
            values.put("stockMode", mode);
            values.put("stockLimit", limit);
            values.put("occupied", used);
            values.put("available", Objects.isNull(limit) ? null : limit - used);
            return change.thenReturn(values);
        }));
    }

    private static long nonNegative(JsonNode value) {
        check(value.isIntegralNumber() && value.canConvertToLong() && value.longValue() >= 0);
        return value.longValue();
    }

    private static long number(Object value) {
        return ((Number) value).longValue();
    }

    private static Object[] one(List<Object[]> rows) {
        if (rows.isEmpty()) {
            throw new NoSuchElementException();
        }
        return rows.get(0);
    }

    static String text(String value, int length) {
        check(StrKit.isNotBlank(value) && value.length() <= length);
        return value;
    }

    static void check(boolean valid) {
        if (!valid) {
            throw new IllegalArgumentException("商品管理参数无效");
        }
    }
}
