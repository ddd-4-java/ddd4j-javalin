/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.annotation;

import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

/**
 * 日志操作类型-枚举
 *
 * @author <a href="https://github.com/wandl">wandl</a>
 */
public enum BusinessType {

    /**
     * 用户登录
     */
    LOGIN("login", "用户登录"),
    /**
     * 用户注销
     */
    LOGOUT("logout", "用户注销"),
    /**
     * 数据写入
     */
    INSERT("insert", "数据写入"),
    /**
     * 数据刪除
     */
    DELETE("delete", "数据刪除"),
    /**
     * 数据更新
     */
    UPDATE("update", "数据更新作"),
    /**
     * 数据查询
     */
    SELECT("select", "数据查询"),
    /**
     * 文件上传
     */
    UPLOAD("upload", "文件上传"),
    /**
     * 文件下载
     */
    DOWNLOAD("download", "文件下载"),
    /**
     * 发送邮件
     */
    EMAIL("email", "发送邮件"),
    /**
     * 发送短信
     */
    SMS("sms", "发送短信");

    private String key;
    private String desc;

    BusinessType(String key, String desc) {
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

    /**
     * 判断是否表示同一类型。
     * @param relation 待比较的业务类型
     * @return 是否表示同一类型
     */
    public boolean equals(BusinessType relation) {
        return this.compareTo(relation) == 0;
    }

    /**
     * 返回所有业务类型的键和说明。
     * @return 所有业务类型的键和说明
     */
    public static List<Map<String, String>> toList() {
        List<Map<String, String>> typeList = new LinkedList<Map<String, String>>();
        for (BusinessType typeEnum : BusinessType.values()) {
            typeList.add(typeEnum.toMap());
        }
        return typeList;
    }

    /**
     * 返回业务类型的键和说明。
     * @return 业务类型的键和说明
     */
    public Map<String, String> toMap() {
        Map<String, String> typeMap = new HashMap<String, String>();
        typeMap.put("key", this.getKey());
        typeMap.put("desc", this.getDesc());
        return typeMap;
    }

}
