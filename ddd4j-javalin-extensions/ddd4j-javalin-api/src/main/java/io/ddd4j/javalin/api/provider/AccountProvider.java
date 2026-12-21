/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.provider;

import io.ddd4j.javalin.api.dao.entities.BaseMap;

import java.util.Map;

/** 查询账号并提交密码重置请求。 */
public interface AccountProvider {

    /**
     * 判断用户名是否已对应账号。
     * @param username 用户名
     * @return 用户名是否已对应账号
     */
    public boolean hasAccount(String username);

    /**
     * 通过页面绑定的参数查询用户信息
     * @param data 业务数据
     * @return 按页面参数查询的账号信息
     */
    public BaseMap getAccount(Map<String, Object> data);

    /**
     * 返回密码重置操作的结果码。
     * @param data 账号与密码重置参数
     * @return 密码重置操作的结果码
     */
    public int resetPwd(Map<String, Object> data);

}
