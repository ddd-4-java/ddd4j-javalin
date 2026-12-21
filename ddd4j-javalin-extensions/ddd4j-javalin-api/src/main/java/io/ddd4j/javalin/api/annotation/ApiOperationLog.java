/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.annotation;

import java.lang.annotation.*;

/**
 * 操作日志注解
 *
 * @author <a href="https://github.com/wandl">wandl</a>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
@Documented
@Inherited
public @interface ApiOperationLog {

    /**
     * 操作模块
     * @return 所属模块名
     */
    String module() default "";

    /**
     * 业务名称
     * @return 业务名称
     */
    String business() default "";

    /**
     * 操作类型
     * @return 记录的业务操作类型
     */
    BusinessType opt();

    /**
     * 是否马上处理
     * @return 是否立即写入操作日志
     */
    boolean immediate() default false;

}
