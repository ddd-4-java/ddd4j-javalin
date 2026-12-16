package io.ddd4j.javalin.sample.client.vo;

import lombok.Value;

/**
 * 登录凭据通过响应数据返回，避免字符串被解释为业务消息。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Value
public class LoginVO {
    /**
     * 根据已校验的字段创建不可变快照。
     * @param token 登录令牌
     */
    public LoginVO(String token) {
        this.token = token;
    }

    String token;
}
