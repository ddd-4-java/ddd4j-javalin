/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.provider;

import java.util.Properties;

/** 读取和更新配置属性。 */
public interface PropertiesProvider {

    /**
     * 返回当前配置集。
     * @return 当前配置集
     */
    public Properties props();

    /**
     * 判断本次配置写入是否成功。
     * @param key 查询键
     * @param value 关联值
     * @return 本次配置写入是否成功
     */
    public boolean set(String key, String value);

    /**
     * 设置配置属性。
     * @param props 配置属性
     */
    public void setProps(Properties props);

}
