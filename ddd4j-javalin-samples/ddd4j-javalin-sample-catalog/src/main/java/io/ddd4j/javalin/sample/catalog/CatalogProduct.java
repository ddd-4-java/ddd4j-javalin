package io.ddd4j.javalin.sample.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** 只映射维护操作定位和锁定商品所需的列，建表由上游交易模块负责。 */
@Entity
@Table(name = "goods_spu")
public class CatalogProduct {
    @Id
    private Long id;
    @Column(name = "tenant_id")
    private String tenantId;
    @Column(name = "spu_code")
    private String code;
    private int deleted;

    /** 供 JPA 加载商品使用。 */
    protected CatalogProduct() {
    }

    Long id() {
        return id;
    }
}
