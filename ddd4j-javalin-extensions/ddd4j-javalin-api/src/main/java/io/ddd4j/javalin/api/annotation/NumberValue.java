package io.ddd4j.javalin.api.annotation;

import io.ddd4j.javalin.api.validation.NumberValueValidator;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/** 按指定表达式约束数字格式。 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.FIELD, ElementType.CONSTRUCTOR, ElementType.PARAMETER, ElementType.TYPE_USE})
@Constraint(validatedBy = {NumberValueValidator.class})
public @interface NumberValue {

    /**
     * 返回校验数字格式的正则表达式。
     * @return 校验数字格式的正则表达式
     */
    String regex() default "^[0-9\\-]+$";

    /**
     * 返回约束未通过时的消息模板。
     * @return 约束未通过时的消息模板
     */
    String message();

    /**
     * 返回约束适用的校验组。
     * @return 约束适用的校验组
     */
    Class<?>[] groups() default {};

    /**
     * 返回携带约束附加信息的类型。
     * @return 携带约束附加信息的类型
     */
    Class<? extends Payload>[] payload() default {};
}
