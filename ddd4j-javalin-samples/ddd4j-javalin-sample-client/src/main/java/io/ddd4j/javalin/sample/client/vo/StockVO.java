package io.ddd4j.javalin.sample.client.vo;

import lombok.Value;

/** 库存读写结果，不限量及未配置时可用数量为空。 */
@Value
public class StockVO {
    /**
     * 根据已校验的字段创建不可变快照。
     * @param stockMode 库存模式
     * @param stockLimit 限量销售上限
     * @param occupied 未取消订单占用的份数
     * @param available 可售余量，非限量时为空
     */
    public StockVO(String stockMode, Long stockLimit, long occupied, Long available) {
        this.stockMode = stockMode;
        this.stockLimit = stockLimit;
        this.occupied = occupied;
        this.available = available;
    }

    String stockMode;
    Long stockLimit;
    long occupied;
    Long available;
}
