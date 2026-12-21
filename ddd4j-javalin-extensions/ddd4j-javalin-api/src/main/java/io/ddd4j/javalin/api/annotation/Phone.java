package io.ddd4j.javalin.api.annotation;

import io.ddd4j.javalin.api.validation.PhoneValueValidator;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/** 声明电话号码的校验规则。 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.FIELD, ElementType.CONSTRUCTOR, ElementType.PARAMETER, ElementType.TYPE_USE})
@Constraint(validatedBy = {PhoneValueValidator.class})
public @interface Phone {

    /**
     * 返回号码所属地区代码。
     * @return 号码所属地区代码
     */
    String lang() default "CN";

    /**
     * 返回号码约束的配置值。
     * @return 号码约束的配置值
     */
    String value() default "";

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
