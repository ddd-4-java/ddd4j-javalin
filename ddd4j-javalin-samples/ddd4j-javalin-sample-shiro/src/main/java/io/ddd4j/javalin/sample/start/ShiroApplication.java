package io.ddd4j.javalin.sample.start;

import io.ddd4j.javalin.sample.bootstrap.CatalogApplication;

/** shiro 模式，全部商品和交易请求使用 mybatisplus。 */
public final class ShiroApplication {
    private ShiroApplication() {
    }

    /**
     * 以当前模块选定的仓储启动本机 HTTP 服务。
     * @param args 可选的本地监听端口
     */
    public static void main(String[] args) {
        CatalogApplication.launch("shiro", "mybatisplus", args);
    }
}
