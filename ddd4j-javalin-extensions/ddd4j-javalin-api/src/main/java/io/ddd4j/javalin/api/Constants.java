/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api;

import org.slf4j.Marker;
import org.slf4j.MarkerFactory;

/** 日志标记、响应状态与主题参数。 */
public class Constants {

    /** 访问日志标记。 */
    public static Marker accessMarker = MarkerFactory.getMarker("io.javalin.access");
    /** 授权日志标记。 */
    public static Marker authzMarker = MarkerFactory.getMarker("io.javalin.authz");
    /** 业务日志标记。 */
    public static Marker bizMarker = MarkerFactory.getMarker("io.javalin.biz");

    /** 成功状态标记。 */
    public static final String RT_SUCCESS = "success";
    /** 失败状态标记。 */
    public static final String RT_FAIL = "fail";
    /** 异常状态标记。 */
    public static final String RT_ERROR = "error";
    /** 主题参数名。 */
    public static final String THEME_PARAM_NAME = "theme";
    /** 默认主题。 */
    public static final String THEME_PARAM_DEFAULT = "default";
    /** 主题样式资源路径。 */
    public static final String THEME_SOURCE_CLASSPATH = "classpath:/static/assets/css/themes/";


    /** 语言参数名。 */
    public static final String LANG_PARAM_NAME = "lang";

}

