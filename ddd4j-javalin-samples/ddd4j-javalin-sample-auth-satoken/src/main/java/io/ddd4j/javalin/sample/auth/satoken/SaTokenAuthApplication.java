package io.ddd4j.javalin.sample.auth.satoken;

import com.google.inject.Guice;
import com.google.inject.Injector;
import io.ddd4j.guice.module.GuiceAnnotationModule;
import io.ddd4j.javalin.auth.satoken.Ddd4jSaTokenJavalinModule;
import io.javalin.Javalin;

/**
 * ddd4j-javalin-auth + sa-token 示例启动类。
 *
 * <p>用 Javalin 编程式 API 注册路由 + Guice 管理依赖注入。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 */
public class SaTokenAuthApplication {

    /**
     * 默认构造方法：启动类仅含静态 {@code main} 入口，无实例状态。
     */
    public SaTokenAuthApplication() {
    }


    /**
     * 组装独立 Guice 容器。演示登录仅监听本机的 8080 端口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        // 独立应用只安装一个 SubjectProvider。完整宿主的装配见商品交易示例。
        Injector injector = Guice.createInjector(
                new GuiceAnnotationModule("io.ddd4j.javalin.sample.auth.satoken"),
                new Ddd4jSaTokenJavalinModule()
        );

        // 注册请求上下文和编程式路由。
        Javalin app = Javalin.create(config -> Ddd4jSaTokenJavalinModule.install(config, injector));
        AuthController controller = injector.getInstance(AuthController.class);
        controller.register(app);
        app.start("127.0.0.1", 8080);
    }

}
