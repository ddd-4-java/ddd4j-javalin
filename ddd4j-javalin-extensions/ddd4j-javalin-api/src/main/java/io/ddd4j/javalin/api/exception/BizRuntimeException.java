/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.exception;

import io.ddd4j.javalin.api.ApiCode;
import io.ddd4j.javalin.api.CustomApiCode;
import org.springframework.core.NestedRuntimeException;

/** 携带业务错误码的运行时异常。 */
@SuppressWarnings("serial")
public class BizRuntimeException extends NestedRuntimeException {

    /**
     * 错误码
     */
    private int code;
    /**
     * 国际化Key
     */
    private String i18n;

    /**
     * 按业务错误码创建携带业务错误码的运行时异常。
     * @param code 业务错误码
     */
    public BizRuntimeException(int code) {
        super("");
        this.code = code;
    }

    /**
     * 按异常消息创建携带业务错误码的运行时异常。
     * @param msg 异常消息
     */
    public BizRuntimeException(String msg) {
        super(msg);
        this.code = ApiCode.SC_FAIL.getCode();
    }

    /**
     * 按业务错误码、异常消息创建携带业务错误码的运行时异常。
     * @param code 业务错误码
     * @param msg 异常消息
     */
    public BizRuntimeException(int code, String msg) {
        super(msg);
        this.code = code;
    }

    /**
     * 按业务错误码、国际化消息键创建携带业务错误码的运行时异常。
     * @param code 业务错误码
     * @param i18n 国际化消息键
     */
    public BizRuntimeException(ApiCode code, String i18n) {
        super(code.getReason());
        this.code = code.getCode();
        this.i18n = i18n;
    }

    /**
     * 按业务错误码、国际化消息键、缺少本地化文案时使用的消息创建携带业务错误码的运行时异常。
     * @param code 业务错误码
     * @param i18n 国际化消息键
     * @param defMsg 缺少本地化文案时使用的消息
     */
    public BizRuntimeException(int code, String i18n, String defMsg) {
        super(defMsg);
        this.code = code;
        this.i18n = i18n;
    }

    /**
     * 按业务错误码、异常消息、引发此异常的原因创建携带业务错误码的运行时异常。
     * @param code 业务错误码
     * @param msg 异常消息
     * @param cause 引发此异常的原因
     */
    public BizRuntimeException(int code, String msg, Throwable cause) {
        super(msg, cause);
        this.code = code;
    }

    /**
     * 按业务错误码、国际化消息键、缺少本地化文案时使用的消息、引发此异常的原因创建携带业务错误码的运行时异常。
     * @param code 业务错误码
     * @param i18n 国际化消息键
     * @param defMsg 缺少本地化文案时使用的消息
     * @param cause 引发此异常的原因
     */
    public BizRuntimeException(int code, String i18n, String defMsg, Throwable cause) {
        super(defMsg, cause);
        this.code = code;
        this.i18n = i18n;
    }

    /**
     * 按业务错误码创建携带业务错误码的运行时异常。
     * @param code 业务错误码
     */
    public BizRuntimeException(CustomApiCode code) {
        super(code.getReason());
        this.code = code.getCode();
    }

    /**
     * 返回业务编码。
     * @return 业务编码
     */
    public int getCode() {
        return code;
    }

    /**
     * 返回国际化消息键。
     * @return 国际化消息键
     */
    public String getI18n() {
        return i18n;
    }

}
