package io.ddd4j.javalin.api.annotation;

import io.ddd4j.javalin.api.validation.AllowedValuesValidator;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/** 限制字段可接受的取值。 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.FIELD, ElementType.CONSTRUCTOR, ElementType.PARAMETER, ElementType.TYPE_USE})
@Constraint(validatedBy = AllowedValuesValidator.class)
public @interface AllowableValues {

    /**
     * 返回约束未通过时的消息模板。
     * @return 约束未通过时的消息模板
     */
    String message() default "invalid values";

    /**
     * 返回校验允许的值。
     * @return 校验允许的值
     */
    String allows() default "";

    /**
     * 判断是否接受空值。
     * @return 是否接受空值
     */
    boolean nullable() default false;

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
