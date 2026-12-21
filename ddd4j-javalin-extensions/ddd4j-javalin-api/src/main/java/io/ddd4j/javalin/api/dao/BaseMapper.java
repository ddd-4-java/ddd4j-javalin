/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.dao;


import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.ddd4j.javalin.api.dao.entities.PaginationEntity;
import io.ddd4j.javalin.api.dao.entities.PairModel;
import org.apache.ibatis.annotations.Param;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 通用Dao接口
 *
 * @param <T> 持有的实体对象
 * @author <a href="https://github.com/wandl">wandl</a>
 */
public interface BaseMapper<T> extends com.baomidou.mybatisplus.core.mapper.BaseMapper<T> {
    /**
     * 更新数据状态
     *
     * @param id 记录主键
     * @param status 状态标记
     * @return 更新的记录数
     */
    int setStatus(@Param("id") Serializable id, @Param("status") Serializable status);

    /**
     * 分页查询
     *
     * @param model 分页查询条件
     * @return 当前页的查询结果
     * @param page 分页参数
     */
    List<T> getPagedList(Page<T> page, @Param("model") PaginationEntity<T> model);

    /**
     * 无分页查询
     *
     * @param t 查询条件实体
     * @return 匹配条件的全部实体
     */
    List<T> getEntityList(T t);

    /**
     * 统计记录数
     *
     * @param t 查询条件实体
     * @return 满足查询条件的记录数
     */
    Long getCount(T t);

    /**
     * 根据唯一ID编码获取记录数
     *
     * @param uid 用户标识
     * @return 匹配用户标识的记录数
     */
    Long getCountByUid(@Param("uid") Serializable uid);

    /**
     * 根据编码获取记录数
     *
     * @param code 业务编码
     * @param origin 原始值
     * @return 匹配业务编码的记录数
     */
    Long getCountByCode(@Param("code") String code, @Param("origin") Object origin);

    /**
     * 根据名称获取记录数
     *
     * @param name 名称
     * @param origin 原始值
     * @return 匹配名称的记录数
     */
    Long getCountByName(@Param("name") String name, @Param("origin") Object origin);

    /**
     * 返回属于指定上级的记录数。
     * @param parent 上级标识
     * @return 属于指定上级的记录数
     */
    Long getCountByParent(@Param("parent") Object parent);

    /**
     * 通过指定key查询对应的唯一值
     *
     * @param key 查询键
     * @return 关联值
     */
    String getValue(@Param("key") String key);

    /**
     * 通过指定key查询多个值
     *
     * @param key 查询键
     * @return 与指定键关联的映射
     */
    Map<String, String> getValues(@Param("key") String key);

    /**
     * 根据key查询该分组下的基础数据
     *
     * @param key 查询键
     * @return 匹配指定键的键值对
     */
    List<PairModel> getPairValues(@Param("key") String key);

    /**
     * 查询一组键值对数据
     *
     * @return 键值对列表
     */
    List<PairModel> getPairList();

}
