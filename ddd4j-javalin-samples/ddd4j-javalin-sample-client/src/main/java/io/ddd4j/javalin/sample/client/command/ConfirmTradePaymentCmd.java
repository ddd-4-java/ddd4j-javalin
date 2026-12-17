package io.ddd4j.javalin.sample.client.command;

import io.ddd4j.core.cqrs.command.Command;
import lombok.ToString;
import lombok.Value;

/**
 * 按租户和订单号确认已收款金额，金额单位为分。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Value
public class ConfirmTradePaymentCmd implements Command {
    /**
     * 根据已校验的字段创建不可变快照。
     * @param tenantId 数据所属租户
     * @param orderNo 租户内订单号
     * @param paidAmountCent 实付金额，单位为分
     * @param idempotencyKey 本次支付的幂等键
     */
    public ConfirmTradePaymentCmd(String tenantId, String orderNo, Long paidAmountCent, String idempotencyKey) {
        this.tenantId = tenantId;
        this.orderNo = orderNo;
        this.paidAmountCent = paidAmountCent;
        this.idempotencyKey = idempotencyKey;
    }

    /**
     * 业务所属租户标识。
     */
    String tenantId;
    /**
     * 租户内唯一的业务订单号。
     */
    String orderNo;
    /**
     * 已确认的实付金额，单位为人民币分。
     */
    Long paidAmountCent;
    /**
     * 请求键仅用于本次支付校验，禁止记录到日志。
     */
    @ToString.Exclude
    String idempotencyKey;
}
