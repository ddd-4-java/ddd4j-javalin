/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.dao.entities;

/** 配对保存错误标识和说明。 */
public class ErrorPair {

    /**
     * 错误编码
     */
    private String key;
    /**
     * 错误描述
     */
    private String desc;

    /** 创建错误条目。 */
    public ErrorPair() {

    }

    /**
     * 按查询键、说明文字创建错误条目。
     * @param key 查询键
     * @param desc 说明文字
     */
    public ErrorPair(String key, String desc) {
        this.key = key;
        this.desc = desc;
    }

    /**
     * 返回标识键。
     * @return 标识键
     */
    public String getKey() {
        return key;
    }

    /**
     * 设置查询键。
     * @param key 查询键
     */
    public void setKey(String key) {
        this.key = key;
    }

    /**
     * 返回说明文字。
     * @return 说明文字
     */
    public String getDesc() {
        return desc;
    }

    /**
     * 设置说明文字。
     * @param desc 说明文字
     */
    public void setDesc(String desc) {
        this.desc = desc;
    }

}
