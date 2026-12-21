/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.provider;

/**
 * 按键查找指定类型的值。
 * @param <T> 数据类型
 */
public interface KeyValueProvider<T> {

    /**
     * 返回指定键对应的值。
     * @param key 查询键
     * @return 指定键对应的值
     */
    public T get(String key);

}
