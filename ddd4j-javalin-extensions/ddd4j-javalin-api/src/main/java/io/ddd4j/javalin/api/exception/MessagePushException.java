package io.ddd4j.javalin.api.exception;


/** 推送消息时的业务异常。 */
@SuppressWarnings("serial")
public class MessagePushException extends BizRuntimeException {

    /**
     * 按业务错误码创建推送消息时的业务异常。
     * @param code 业务错误码
     */
    public MessagePushException(int code) {
        super(code);
    }

    /**
     * 按异常消息创建推送消息时的业务异常。
     * @param msg 异常消息
     */
    public MessagePushException(String msg) {
        super(msg);
    }

    /**
     * 按业务错误码、异常消息创建推送消息时的业务异常。
     * @param code 业务错误码
     * @param msg 异常消息
     */
    public MessagePushException(int code, String msg) {
        super(code, msg);
    }

    /**
     * 按业务错误码、国际化消息键、缺少本地化文案时使用的消息创建推送消息时的业务异常。
     * @param code 业务错误码
     * @param i18n 国际化消息键
     * @param defMsg 缺少本地化文案时使用的消息
     */
    public MessagePushException(int code, String i18n, String defMsg) {
        super(code, i18n, defMsg);
    }

    /**
     * 按业务错误码、异常消息、引发此异常的原因创建推送消息时的业务异常。
     * @param code 业务错误码
     * @param msg 异常消息
     * @param cause 引发此异常的原因
     */
    public MessagePushException(int code, String msg, Throwable cause) {
        super(code, msg, cause);
    }

    /**
     * 按业务错误码、国际化消息键、缺少本地化文案时使用的消息、引发此异常的原因创建推送消息时的业务异常。
     * @param code 业务错误码
     * @param i18n 国际化消息键
     * @param defMsg 缺少本地化文案时使用的消息
     * @param cause 引发此异常的原因
     */
    public MessagePushException(int code, String i18n, String defMsg, Throwable cause) {
        super(code, i18n, defMsg, cause);
    }

}
