package io.ddd4j.javalin.sample.client.command;

import io.ddd4j.core.cqrs.command.Command;
import lombok.Value;

/**
 * 交易订单已有状态的变更命令。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Value
public class ChangeTradeOrderCmd implements Command {
    /**
     * 根据已校验的字段创建不可变快照。
     * @param tenantId 数据所属租户
     * @param orderNo 租户内订单号
     * @param action 状态转换动作
     */
    public ChangeTradeOrderCmd(String tenantId, String orderNo, Action action) {
        this.tenantId = tenantId;
        this.orderNo = orderNo;
        this.action = action;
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
     * 取消或完成履约的状态变更动作。
     */
    Action action;

    /**
     * 允许执行的订单状态迁移。
     *
     * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
     * @since 2.0.x
     */
    public enum Action {
        /**
         * 取消尚未支付的订单。
         */
        CANCEL,
        /**
         * 完成已确认订单的履约。
         */
        FULFILL
    }
}
