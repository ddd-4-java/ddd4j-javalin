package io.ddd4j.javalin.sample.domain.goods.model;

import io.ddd4j.core.ddd.model.ValueObject;
import io.ddd4j.javalin.sample.domain.goods.exception.GoodsStateConflict;
import lombok.AllArgsConstructor;
import lombok.Value;

import java.util.Map;
import java.util.Objects;

/**
 * 门店可购买的目录规格及成交依据。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Value
@AllArgsConstructor
public class GoodsSkuOffer implements ValueObject {
    /**
     * 目录规格主键。
     */
    private Long skuId;
    /**
     * 下单时的商品名称。
     */
    private String spuName;
    /**
     * 下单时的规格名称。
     */
    private String skuName;
    /**
     * 成交单价，单位为分。
     */
    private Long salePriceCent;

    /** 已锁定的销售上限，空表示不限量。 */
    private Long stockLimit;

    /**
     * 生成不限量的成交依据。
     * @param skuId 规格标识
     * @param spuName 商品名称
     * @param skuName 规格名称
     * @param salePriceCent 成交单价
     */
    public GoodsSkuOffer(Long skuId, String spuName, String skuName, Long salePriceCent) {
        this(skuId, spuName, skuName, salePriceCent, null);
    }

    /**
     * 同一订单允许重复规格，合计数量不能超过锁内读取的可用余额。
     * @param requested 当前订单中各规格的累计数量
     * @param quantity 本行购买量
     * @param occupied 其他未取消订单占用量
     */
    public void reserve(Map<Long, Long> requested, long quantity, long occupied) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("数量必须为正");
        }
        if (Objects.nonNull(stockLimit)) {
            long previous = requested.getOrDefault(skuId, 0L);
            if (occupied < 0 || occupied > stockLimit || quantity > stockLimit - occupied - previous) {
                throw new GoodsStateConflict("可售库存不足");
            }
            requested.put(skuId, previous + quantity);
        }
    }
}
