/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.dto;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/** 接口数据传输对象基类。 */
@Data
public abstract class BaseDTO {

    /**
     * 请求发生的时间
     */
    @ApiModelProperty(value = "请求发生的时间", hidden = true)
    private long currentTimeMillis;

}
