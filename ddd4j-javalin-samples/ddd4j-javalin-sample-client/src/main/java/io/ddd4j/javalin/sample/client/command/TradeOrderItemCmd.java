package io.ddd4j.javalin.sample.client.command;

import lombok.Data;

/**
 * 一条购买请求，按请求中的顺序生成稳定行号。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Data
public class TradeOrderItemCmd {
    /** 创建空对象，供请求绑定或结果映射填充字段。 */
    public TradeOrderItemCmd() {
    }

    /**
     * 租户内的规格编码。
     */
    private String skuCode;
    /**
     * 购买件数。
     */
    private Long quantity;
}
