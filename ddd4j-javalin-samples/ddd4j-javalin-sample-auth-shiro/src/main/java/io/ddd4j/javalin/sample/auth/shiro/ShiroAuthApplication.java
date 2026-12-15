package io.ddd4j.javalin.sample.auth.shiro;

import com.google.inject.Guice;
import com.google.inject.Injector;
import io.ddd4j.guice.module.GuiceAnnotationModule;
import io.ddd4j.javalin.auth.shiro.Ddd4jShiroJavalinModule;
import io.javalin.Javalin;

/**
 * ddd4j-javalin-auth + Shiro 示例启动类。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 */
public class ShiroAuthApplication {

    /**
     * 默认构造方法：启动类仅含静态 {@code main} 入口，无实例状态。
     */
    public ShiroAuthApplication() {
    }


    /**
     * 组装独立 Guice 容器。演示登录仅监听本机的 8080 端口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        // 独立应用只安装一个 SubjectProvider。完整宿主的装配见商品交易示例。
        Injector injector = Guice.createInjector(
                new GuiceAnnotationModule("io.ddd4j.javalin.sample.auth.shiro"),
                new Ddd4jShiroJavalinModule()
        );

        Javalin app = Javalin.create();
        Ddd4jShiroJavalinModule.registerExceptionHandler(app);
        AuthController controller = injector.getInstance(AuthController.class);
        controller.register(app);
        app.start("127.0.0.1", 8080);
    }

}
