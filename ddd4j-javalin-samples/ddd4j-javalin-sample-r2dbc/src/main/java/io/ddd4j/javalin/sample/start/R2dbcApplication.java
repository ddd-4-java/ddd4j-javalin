package io.ddd4j.javalin.sample.start;

import io.ddd4j.javalin.sample.bootstrap.CatalogApplication;
import io.ddd4j.javalin.sample.infrastructure.r2dbc.R2dbcTradeSession;

/** plain 模式，全部商品和交易请求使用 r2dbc。 */
public final class R2dbcApplication {
    private R2dbcApplication() {
    }

    /**
     * 以当前模块选定的仓储启动本机 HTTP 服务。
     * @param args 可选的本地监听端口
     */
    public static void main(String[] args) {
        CatalogApplication.launch("plain", "r2dbc", args, R2dbcTradeSession::open);
    }
}
