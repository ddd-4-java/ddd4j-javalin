package io.ddd4j.javalin.sample.domain.trade.query;

import io.ddd4j.core.cqrs.query.Query;
import io.ddd4j.javalin.sample.domain.trade.model.TradeOrder;
import lombok.EqualsAndHashCode;
import lombok.Value;

/**
 * 按租户和订单号查询交易快照。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Value
@EqualsAndHashCode(callSuper = false)
public class TradeOrderQuery extends Query<TradeOrder> {
    /**
     * 根据已校验的字段创建不可变快照。
     * @param tenantId 数据所属租户
     * @param orderNo 租户内订单号
     */
    public TradeOrderQuery(String tenantId, String orderNo) {
        this.tenantId = tenantId;
        this.orderNo = orderNo;
    }

    /**
     * 租户编号。
     */
    String tenantId;
    /**
     * 租户内订单编号。
     */
    String orderNo;
}
