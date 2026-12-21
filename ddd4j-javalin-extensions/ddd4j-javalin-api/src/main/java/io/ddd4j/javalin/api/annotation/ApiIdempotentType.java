/**
 * Copyright (C) 2018 Hiwepy (http://hiwepy.io).
 * All Rights Reserved.
 */
package io.ddd4j.javalin.api.annotation;

import java.util.NoSuchElementException;

/**
 * 幂等方式
 */
public enum ApiIdempotentType {

    /**
     * 通过请求参数中的token值实现幂等
     */
    TOKEN,
    /**
     * 通过参数值
     */
    ARGS;

    /**
     * 判断是否表示同一类型。
     * @param type 类型标识
     * @return 是否表示同一类型
     */
    public boolean equals(ApiIdempotentType type) {
        return this.compareTo(type) == 0;
    }

    /**
     * 判断是否表示同一类型。
     * @param type 类型标识
     * @return 是否表示同一类型
     */
    public boolean equals(String type) {
        return this.compareTo(ApiIdempotentType.valueOfIgnoreCase(type)) == 0;
    }

    /**
     * 返回忽略大小写匹配的幂等类型。
     * @param type 类型标识
     * @return 忽略大小写匹配的幂等类型
     */
    public static ApiIdempotentType valueOfIgnoreCase(String type) {

        for (ApiIdempotentType typeEnum : ApiIdempotentType.values()) {
            if (typeEnum.name().equals(type)) {
                return typeEnum;
            }
        }
        throw new NoSuchElementException("Cannot found AliIdempotentType with type '" + type + "'.");
    }

}
