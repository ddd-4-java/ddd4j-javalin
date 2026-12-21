package io.ddd4j.javalin.api.annotation;

import java.lang.annotation.*;

/** 配置方法调用的幂等键、有效期与重试行为。 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface ApiIdempotent {

    /**
     * 幂等Key：默认为空；
     * type为Args时自动获取 @RequestMapping、@PostMapping、@GetMapping、@PutMapping、@DeleteMapping、@PatchMapping 的 value 值；
     * type为Token时该值用于告诉拦截器取值的参数名
     * @return 幂等键或用于计算键的表达式
     */
    String value() default "";

    /**
     * 幂等方式
     * @return 生成幂等键使用的策略
     */
    ApiIdempotentType type() default ApiIdempotentType.ARGS;

    /**
     * 是否启用 Spring Expression Language(SpEL) 表达式解析value值
     * @return 是否按表达式解析键
     */
    boolean spel() default false;

    /**
     * 是否将参数作为幂等key的一部分
     * @return 幂等键是否包含调用参数
     */
    boolean withArgs() default false;

    /**
     * 幂等过期时间，默认 2000 毫秒，即：在此时间段内，对API进行幂等处理。
     * @return 幂等键有效期（毫秒）
     */
    long expireMillis() default 2000;

    /**
     * 重试次数，默认0
     * @return 允许重试的次数
     */
    int retryTimes() default 0;

    /**
     * 重试间隔时间，单位：ms，默认100
     * @return 相邻重试间隔（毫秒）
     */
    long retryInterval() default 100;

    /**
     * 是否自动进行解锁操作，默认：false, 等待key过期
     * @return 执行后是否释放幂等锁
     */
    boolean unlock() default false;

}
