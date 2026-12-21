package io.ddd4j.javalin.api.exception;

import io.ddd4j.javalin.api.ApiCode;

/** 支付业务处理失败。 */
@SuppressWarnings("serial")
public class PayException extends BizRuntimeException {

    /**
     * 按业务错误码、国际化消息键创建支付业务处理失败。
     * @param code 业务错误码
     * @param i18n 国际化消息键
     */
    public PayException(ApiCode code, String i18n) {
        super(code, i18n);
    }

    /**
     * 按业务错误码、国际化消息键、缺少本地化文案时使用的消息创建支付业务处理失败。
     * @param code 业务错误码
     * @param i18n 国际化消息键
     * @param defMsg 缺少本地化文案时使用的消息
     */
    public PayException(int code, String i18n, String defMsg) {
        super(code, i18n, defMsg);
    }

    /**
     * 按业务错误码、异常消息、引发此异常的原因创建支付业务处理失败。
     * @param code 业务错误码
     * @param msg 异常消息
     * @param cause 引发此异常的原因
     */
    public PayException(int code, String msg, Throwable cause) {
        super(code, msg, cause);
    }

}
