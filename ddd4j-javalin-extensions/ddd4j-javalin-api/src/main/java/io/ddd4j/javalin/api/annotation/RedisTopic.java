package io.ddd4j.javalin.api.annotation;

import java.lang.annotation.*;

/** 声明订阅频道和匹配模式。 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
public @interface RedisTopic {

    /**
     * 返回匹配订阅频道的模式。
     * @return 匹配订阅频道的模式
     */
    String pattern() default "";

    /**
     * 返回订阅的频道。
     * @return 订阅的频道
     */
    String channel() default "";

}
