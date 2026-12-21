package io.ddd4j.javalin.api.exception;

import io.ddd4j.javalin.api.ApiCode;

/** 调用参数不符合约定。 */
@SuppressWarnings("serial")
public class ParamException extends BizRuntimeException {

    /**
     * 按业务错误码、国际化消息键创建调用参数不符合约定。
     * @param code 业务错误码
     * @param i18n 国际化消息键
     */
    public ParamException(ApiCode code, String i18n) {
        super(code, i18n);
    }

    /**
     * 按业务错误码、国际化消息键、缺少本地化文案时使用的消息创建调用参数不符合约定。
     * @param code 业务错误码
     * @param i18n 国际化消息键
     * @param defMsg 缺少本地化文案时使用的消息
     */
    public ParamException(int code, String i18n, String defMsg) {
        super(code, i18n, defMsg);
    }

    /**
     * 按业务错误码、异常消息、引发此异常的原因创建调用参数不符合约定。
     * @param code 业务错误码
     * @param msg 异常消息
     * @param cause 引发此异常的原因
     */
    public ParamException(int code, String msg, Throwable cause) {
        super(code, msg, cause);
    }

}
