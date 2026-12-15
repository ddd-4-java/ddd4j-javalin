package io.ddd4j.javalin.sample.catalog;

import io.ddd4j.javalin.sample.catalog.CatalogStore.Sql;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 先按父表稳定键分页，再一次取回整页明细，避免按 SKU 或订单行拆页。 */
final class CatalogPages {
    private static final String GOODS = "SELECT p.spu_code,p.spu_name,p.is_on_sale,s.sku_code,s.sku_name,"
            + "s.sale_price_cent,s.stock_mode,s.stock_limit FROM (SELECT * FROM goods_spu ";
    private static final String SKUS = ") p JOIN goods_sku s ON p.tenant_id=s.tenant_id AND p.id=s.spu_id "
            + "AND s.deleted=0 ORDER BY ";
    private static final String ORDERS = "SELECT p.order_no,p.order_state,p.gross_amount_cent,i.line_no,"
            + "i.product_name_snapshot,i.sku_name_snapshot,i.unit_price_cent,i.quantity FROM (SELECT * FROM trade_order ";
    private static final String ITEMS = ") p JOIN trade_order_item i ON p.tenant_id=i.tenant_id AND p.id=i.order_id "
            + "AND i.deleted=0 ORDER BY p.id DESC,i.line_no";
    private static final String TENANT = "WHERE tenant_id=? AND deleted=0 ";

    private CatalogPages() {
    }

    static Mono<Map<String, Object>> page(Sql sql, String tenant, boolean orders, String filter, int page, int size) {
        String condition = TENANT;
        List<Object> values = new ArrayList<>();
        values.add(tenant);
        if (!filter.isEmpty()) {
            condition += orders ? "AND order_state=? " : "AND LOCATE(?,spu_name)>0 ";
            values.add(filter);
        }
        String count = "SELECT COUNT(*) FROM " + (orders ? "trade_order " : "goods_spu ") + condition;
        String select = (orders ? ORDERS : GOODS) + condition + "ORDER BY id DESC LIMIT ? OFFSET ?"
                + (orders ? ITEMS : SKUS + "p.id DESC,s.id");
        Object[] arguments = values.toArray();
        values.add(size);
        values.add((long) (page - 1) * size);
        return sql.query(count, arguments).flatMap(total -> sql.query(select, values.toArray())
                .map(rows -> Map.of("total", total.get(0)[0], "current", page, "size", size,
                        "records", assemble(rows, orders))));
    }

    static Mono<List<Map<String, Object>>> batch(Sql sql, String tenant, List<String> codes) {
        List<String> values = new ArrayList<>();
        values.add(tenant);
        values.addAll(codes);
        String keys = String.join(",", Collections.nCopies(codes.size(), "?"));
        return sql.query(GOODS + TENANT + "AND spu_code IN (" + keys + ")" + SKUS + "p.spu_code,s.id", values.toArray())
                .map(rows -> assemble(rows, false));
    }

    private static List<Map<String, Object>> assemble(List<Object[]> rows, boolean orders) {
        List<Map<String, Object>> records = new ArrayList<>();
        List<Map<String, Object>> details = new ArrayList<>();
        String last = null;
        for (Object[] row : rows) {
            String code = row[0].toString();
            if (!code.equals(last)) {
                details = new ArrayList<>();
                records.add(orders
                        ? Map.of("orderNo", code, "orderState", row[1], "grossAmountCent", row[2], "items", details)
                        : Map.of("spuCode", code, "spuName", row[1], "isOnSale", asBoolean(row[2]) ? 1 : 0, "skus", details));
                last = code;
            }
            Map<String, Object> detail = new LinkedHashMap<>();
            if (orders) {
                detail.put("lineNo", row[3]);
                detail.put("productNameSnapshot", row[4]);
                detail.put("skuNameSnapshot", row[5]);
                detail.put("unitPriceCent", row[6]);
                detail.put("quantity", row[7]);
            } else {
                detail.put("skuCode", row[3]);
                detail.put("skuName", row[4]);
                detail.put("salePriceCent", row[5]);
                detail.put("stockMode", row[6]);
                detail.put("stockLimit", row[7]);
            }
            details.add(detail);
        }
        return records;
    }

    private static boolean asBoolean(Object value) {
        return value instanceof Boolean ? (Boolean) value : ((Number) value).intValue() != 0;
    }
}
