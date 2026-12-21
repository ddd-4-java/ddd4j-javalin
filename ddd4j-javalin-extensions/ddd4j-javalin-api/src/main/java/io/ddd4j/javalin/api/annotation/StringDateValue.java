package io.ddd4j.javalin.api.annotation;

import io.ddd4j.javalin.api.validation.StringDateValueValidator;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/** 指定日期字符串的格式。 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.FIELD, ElementType.CONSTRUCTOR, ElementType.PARAMETER, ElementType.TYPE_USE})
@Constraint(validatedBy = {StringDateValueValidator.class})
public @interface StringDateValue {

    /**
     * 返回日期匹配格式。
     * @return 日期匹配格式
     */
    String pattern() default "yyyy-MM-dd";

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
