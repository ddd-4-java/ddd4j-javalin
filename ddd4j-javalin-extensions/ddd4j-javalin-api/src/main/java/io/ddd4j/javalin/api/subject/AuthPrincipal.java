package io.ddd4j.javalin.api.subject;

import lombok.Data;

/** 记录已识别用户的标识。 */
@Data
public class AuthPrincipal {

    String uid;

}
