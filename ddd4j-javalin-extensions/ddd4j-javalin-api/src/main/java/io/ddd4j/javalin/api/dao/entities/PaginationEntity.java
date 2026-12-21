/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.dao.entities;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.core.metadata.OrderItem;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * 分页查询的页号、记录数和排序条件。
 * @param <T> 数据类型
 */
@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = false)
@SuppressWarnings("serial")
public class PaginationEntity<T> extends BaseEntity<T> {

    /** 默认每页记录数。 */
    protected static final int DEFAULT_LIMIT = 15;

    /**
     * 分页起始位置
     */
    @TableField(exist = false)
    private int offset = 0;
    /**
     * 每页记录数
     */
    @TableField(exist = false)
    private int limit = 15;
    /**
     * 当前页码
     */
    @TableField(exist = false)
    private int pageNo;
    /**
     * 总页数
     */
    @TableField(exist = false)
    private int totalPage;
    /**
     * 总记录数
     */
    @TableField(exist = false)
    private int totalCount;

    /**
     * 排序信息
     */
    @TableField(exist = false)
    private List<OrderItem> orders;

    /**
     * 返回当前页码。
     * @return 当前页码
     */
    public int getPageNo() {
        return pageNo < 0 ? (getOffset() / getLimit() + 1) : pageNo;
    }

    /**
     * 设置当前页码。
     * @param pageNo 当前页码
     */
    public void setPageNo(int pageNo) {
        this.pageNo = pageNo;
    }


    /**
     * 返回起始记录偏移量。
     * @return 起始记录偏移量
     */
    public int getOffset() {
        // 计算第一条记录的位置，Oracle分页是通过rownum进行的，而rownum是从1开始的
        return offset < 0 ? (pageNo < 0 ? 0 : ((getPageNo() - 1) * getLimit() + 1)) : offset;
    }

    /**
     * 设置起始记录偏移量。
     * @param offset 起始记录偏移量
     */
    public void setOffset(int offset) {
        this.offset = offset;
    }

    /**
     * 返回每页记录数。
     * @return 每页记录数
     */
    public int getLimit() {
        return limit <= 0 ? DEFAULT_LIMIT : limit;
    }

    /**
     * 设置每页记录数。
     * @param limit 每页记录数
     */
    public void setLimit(int limit) {

        this.limit = limit;
    }

    /** 将页码减一，最低为零。 */
    public void prevPage() {
        setPageNo((getPageNo() - 1) > 0 ? getPageNo() - 1 : 0);
    }

    /** 将页码加一。 */
    public void nextPage() {
        setPageNo(getPageNo() + 1);
    }

    /**
     * 返回总页数。
     * @return 总页数
     */
    public int getTotalPage() {
        return totalPage;
    }

    /**
     * 设置总页数。
     * @param totalPage 总页数
     */
    public void setTotalPage(int totalPage) {
        this.totalPage = totalPage;
    }

    /**
     * 返回记录总数。
     * @return 记录总数
     */
    public int getTotalCount() {
        return totalCount;
    }

    /**
     * 设置记录总数。
     * @param totalCount 记录总数
     */
    public void setTotalCount(int totalCount) {
        this.totalCount = totalCount;
    }

    /**
     * 返回排序条件。
     * @return 排序条件
     */
    public List<OrderItem> getOrders() {
        return orders;
    }

    /**
     * 设置排序条件。
     * @param orders 排序条件
     */
    public void setOrders(List<OrderItem> orders) {
        this.orders = orders;
    }

}
