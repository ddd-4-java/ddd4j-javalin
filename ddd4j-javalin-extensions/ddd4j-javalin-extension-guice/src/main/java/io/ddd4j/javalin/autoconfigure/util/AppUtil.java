package io.ddd4j.javalin.autoconfigure.util;

import cn.hutool.core.io.resource.ResourceUtil;

/** 读取应用所需的 SQL 资源。 */
public class AppUtil {
    /** 读取 sql 目录下的 UTF-8 脚本。
     * @param name 不带扩展名的脚本名
     * @return 脚本正文
     */
    public static String loadSql(String name) {
        return ResourceUtil.readUtf8Str("sql/" + name + ".sql");
    }
}
