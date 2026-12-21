package io.ddd4j.javalin.api.message;

/** 短信和邮件消息的字段名。 */
public final class MessageKey {

    /**
     * 默认：default
     */
    public static final String DEFAULT_STRATEGY = "default";

    /** 短信收件人键。 */
    public static final String SMS_SENDTO = "sms.sendTo";
    /** 短信内容键。 */
    public static final String SMS_CONTENT = "sms.content";

    /** 邮件收件人键。 */
    public static final String MAIL_SENDTO = "mail.mailto";
    /** 邮件主题键。 */
    public static final String MAIL_SUBJECT = "mail.subject";
    /** 邮件正文键。 */
    public static final String MAIL_CONTENT = "mail.content";

}
