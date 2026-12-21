package io.ddd4j.javalin.api.utils;

/**
 * A provider of randomized {@link String} values.
 */
public class RandomString extends hitool.core.lang3.RandomString {

    /** 创建随机字符串生成器。 */
    public RandomString() {
        super();
    }

    /**
     * 按字符数创建随机字符串生成器。
     * @param length 字符数
     */
    public RandomString(int length) {
        super(length);
    }

}
