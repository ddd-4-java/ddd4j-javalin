package io.ddd4j.javalin.api.annotation;

import java.lang.annotation.*;

/** 声明套接字端点的映射路径。 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Documented
public @interface WebSocketMapping {

    /**
     * 返回端点映射路径。
     * @return 端点映射路径
     */
    String value() default "";

}
