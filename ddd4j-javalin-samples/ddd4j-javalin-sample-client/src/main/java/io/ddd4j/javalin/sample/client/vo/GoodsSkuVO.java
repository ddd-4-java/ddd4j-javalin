package io.ddd4j.javalin.sample.client.vo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 规格与当前报价的对外视图，不暴露领域事件和仓储。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class GoodsSkuVO {
    /** 创建空对象，供请求绑定或结果映射填充字段。 */
    public GoodsSkuVO() {
    }

    private Long id;
    private String tenantId;
    private Long spuId;
    private String skuCode;
    private String skuName;
    private Long salePriceCent;
    private Long listPriceCent;
    private String stockMode;
    private Long stockLimit;
    private Long createdBy;
    private LocalDateTime createdTime;
    private Long updatedBy;
    private LocalDateTime updatedTime;
    private Integer deleted;
}
