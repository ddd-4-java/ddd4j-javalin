package io.ddd4j.javalin.sample.client.command;

import lombok.Data;

/** 规格库存编辑。只有 LIMITED 模式允许传入上限。 */
@Data
public class StockSettings {
    /** 创建空对象，供请求绑定或结果映射填充字段。 */
    public StockSettings() {
    }

    /** 库存模式。 */
    private String stockMode;
    /** 可售数量上限。 */
    private Long stockLimit;
}
