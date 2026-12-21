/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.web;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.ddd4j.javalin.api.ApiCode;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.util.Collections;
import java.util.List;


/**
 * 封装结果记录与分页信息。
 * @param <T> 数据类型
 */
@ApiModel(value = "Result", description = "分页查询结果对象")
@Data
public class Result<T> {

    /**
     * 状态码
     */
    @ApiModelProperty(name = "code", dataType = "String", value = "状态码")
    private int code = ApiCode.SC_SUCCESS.getCode();
    /**
     * 当前页码
     */
    @ApiModelProperty(name = "current", dataType = "Long", value = "当前页码")
    private long current;
    /**
     * 每页显示条数，默认 15
     */
    @ApiModelProperty(name = "size", dataType = "Long", value = "每页显示条数，默认 15")
    private long size = 15;
    /**
     * 总页码
     */
    @ApiModelProperty(name = "pages", dataType = "Long", value = "总页码")
    private long pages;
    /**
     * 总记录数
     */
    @ApiModelProperty(name = "total", dataType = "Long", value = "总记录数")
    private long total;
    /**
     * 数据集：bootstrap-table要求服务器返回的json包含：total，rows；不想修改前端的默认配置
     */
    @ApiModelProperty(name = "rows", dataType = "java.util.List<T>", value = "数据集")
    private List<T> rows = Collections.emptyList();

    /** 创建查询结果。 */
    public Result() {
    }

    /**
     * 按结果记录创建查询结果。
     * @param rows 结果记录
     */
    public Result(List<T> rows) {

        this.total = rows.size();
        this.current = 1;
        this.size = rows.size();
        this.pages = 1;
        this.rows = rows;

    }

    /**
     * 按分页查询结果、结果记录创建查询结果。
     * @param pageResult 分页查询结果
     * @param rows 结果记录
     */
    @SuppressWarnings("rawtypes")
    public Result(Page pageResult, List<T> rows) {

        this.total = pageResult.getTotal();
        this.current = pageResult.getCurrent();
        this.size = pageResult.getSize();
        this.pages = pageResult.getPages();
        this.rows = rows;

    }

}
