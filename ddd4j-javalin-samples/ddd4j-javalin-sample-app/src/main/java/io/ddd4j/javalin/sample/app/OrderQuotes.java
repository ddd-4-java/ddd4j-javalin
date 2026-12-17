package io.ddd4j.javalin.sample.app;

import io.ddd4j.javalin.sample.client.command.PlaceTradeOrderCmd;
import io.ddd4j.javalin.sample.client.command.TradeOrderItemCmd;
import io.ddd4j.javalin.sample.domain.goods.model.GoodsSkuOffer;
import io.ddd4j.javalin.sample.domain.trade.model.TradeOrder;
import io.ddd4j.javalin.sample.domain.trade.model.TradeOrderItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 仅在当前下单事务中持有报价。同步与响应式仓储遵循同一取锁顺序。 */
final class OrderQuotes {
    private final PlaceTradeOrderCmd command;
    private final Map<String, GoodsSkuOffer> offers = new HashMap<>();
    private final Map<Long, Long> occupied = new HashMap<>();

    OrderQuotes(PlaceTradeOrderCmd command) {
        this.command = command;
    }

    List<String> codes() {
        return command.getItems().stream().map(TradeOrderItemCmd::getSkuCode).distinct().sorted().toList();
    }

    void add(String code, GoodsSkuOffer offer, long used) {
        offers.put(code, offer);
        occupied.put(offer.getSkuId(), used);
    }

    TradeOrder place() {
        String tenant = command.getTenantId();
        List<TradeOrderItem> lines = new ArrayList<>();
        Map<Long, Long> requested = new HashMap<>();
        // 取锁顺序与行号无关。按持久化主键累计，避免多行或等价编码绕过限量。
        for (TradeOrderItemCmd item : command.getItems()) {
            GoodsSkuOffer offer = offers.get(item.getSkuCode());
            offer.reserve(requested, item.getQuantity(), occupied.get(offer.getSkuId()));
            lines.add(TradeOrderItem.fromOffer(tenant, lines.size() + 1, offer, item.getQuantity()));
        }
        return TradeOrder.place(tenant, command.getOrderNo(), command.getShopId(), lines);
    }
}
