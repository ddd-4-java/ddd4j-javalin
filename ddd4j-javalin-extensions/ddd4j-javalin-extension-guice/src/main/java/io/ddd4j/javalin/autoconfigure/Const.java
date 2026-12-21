package io.ddd4j.javalin.autoconfigure;

/** 读写、缓存绑定名称及时间单位。 */
public class Const {
    /** 读操作绑定名。 */
    public static final String READ = "read";
    /** 写操作绑定名。 */
    public static final String WRITE = "write";
    /** 缓存绑定名。 */
    public static final String CACHE = "cache";

    /** 按二十四小时计算的一天毫秒数。 */
    public static final Long DAY_MS = 24 * 3600 * 1000L;

}
