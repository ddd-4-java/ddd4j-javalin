package io.ddd4j.javalin.api.exception;

import io.ddd4j.javalin.api.ApiCode;
import org.springframework.core.NestedRuntimeException;

/** 幂等校验失败。 */
@SuppressWarnings("serial")
public class IdempotentException extends NestedRuntimeException {

    /**
     * 错误码
     */
    private int code;
    /**
     * 国际化Key
     */
    private String i18n;

    /**
     * 按业务错误码创建幂等校验失败。
     * @param code 业务错误码
     */
    public IdempotentException(int code) {
        super("");
        this.code = code;
    }

    /**
     * 按异常消息创建幂等校验失败。
     * @param msg 异常消息
     */
    public IdempotentException(String msg) {
        super(msg);
        this.code = ApiCode.SC_FAIL.getCode();
    }

    /**
     * 按业务错误码、异常消息创建幂等校验失败。
     * @param code 业务错误码
     * @param msg 异常消息
     */
    public IdempotentException(int code, String msg) {
        super(msg);
        this.code = code;
    }

    /**
     * 按业务错误码、国际化消息键创建幂等校验失败。
     * @param code 业务错误码
     * @param i18n 国际化消息键
     */
    public IdempotentException(ApiCode code, String i18n) {
        super(code.getReason());
        this.code = code.getCode();
        this.i18n = i18n;
    }

    /**
     * 按业务错误码、国际化消息键、缺少本地化文案时使用的消息创建幂等校验失败。
     * @param code 业务错误码
     * @param i18n 国际化消息键
     * @param defMsg 缺少本地化文案时使用的消息
     */
    public IdempotentException(int code, String i18n, String defMsg) {
        super(defMsg);
        this.code = code;
        this.i18n = i18n;
    }

    /**
     * 按业务错误码、异常消息、引发此异常的原因创建幂等校验失败。
     * @param code 业务错误码
     * @param msg 异常消息
     * @param cause 引发此异常的原因
     */
    public IdempotentException(int code, String msg, Throwable cause) {
        super(msg, cause);
        this.code = code;
    }

    /**
     * 按业务错误码、国际化消息键、缺少本地化文案时使用的消息、引发此异常的原因创建幂等校验失败。
     * @param code 业务错误码
     * @param i18n 国际化消息键
     * @param defMsg 缺少本地化文案时使用的消息
     * @param cause 引发此异常的原因
     */
    public IdempotentException(int code, String i18n, String defMsg, Throwable cause) {
        super(defMsg, cause);
        this.code = code;
        this.i18n = i18n;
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
