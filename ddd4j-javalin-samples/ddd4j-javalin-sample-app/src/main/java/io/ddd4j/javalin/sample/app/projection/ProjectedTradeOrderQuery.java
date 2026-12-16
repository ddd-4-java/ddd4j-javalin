package io.ddd4j.javalin.sample.app.projection;

import lombok.Value;

/**
 * 查询已经构建的交易视图。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Value
public class ProjectedTradeOrderQuery {
    /**
     * 保存本次请求的不可变数据。
     * @param tenantId 数据所属租户
     * @param orderNo 租户内订单号
     */
    public ProjectedTradeOrderQuery(String tenantId, String orderNo) {
        this.tenantId = tenantId;
        this.orderNo = orderNo;
    }

    /**
     * 业务所属租户标识。
     */
    String tenantId;
    /**
     * 租户内唯一的业务订单号。
     */
    String orderNo;
}
