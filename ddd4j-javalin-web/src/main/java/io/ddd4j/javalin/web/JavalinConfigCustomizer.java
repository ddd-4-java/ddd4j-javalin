package io.ddd4j.javalin.web;

import com.google.inject.Injector;
import io.javalin.config.JavalinConfig;

/**
 * 供 Guice 模块在脚手架启动时配置 Javalin。
 */
@FunctionalInterface
public interface JavalinConfigCustomizer {

    /**
     * 在服务器启动前追加应用配置。
     *
     * @param config 当前 Javalin 配置
     * @param injector 当前应用的 Guice 容器
     */
    void customize(JavalinConfig config, Injector injector);
}
