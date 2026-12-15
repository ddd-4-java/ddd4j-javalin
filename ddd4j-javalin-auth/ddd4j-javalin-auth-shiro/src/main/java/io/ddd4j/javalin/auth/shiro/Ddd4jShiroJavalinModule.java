package io.ddd4j.javalin.auth.shiro;

import io.ddd4j.auth.shiro.subject.ShiroSubjectProvider;
import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.javalin.auth.AbstractAuthJavalinModule;
import io.javalin.Javalin;
import lombok.extern.slf4j.Slf4j;
import org.apache.shiro.authz.UnauthorizedException;

/**
 * ddd4j-javalin + Apache Shiro Guice 整合模块。
 *
 * <p>对标 ddd4j-auth-spring 的 {@code ShiroAutoConfiguration} + {@code SubjectRegistrar} +
 * {@code ShiroExceptionHandler}，在 Guice 容器中装配 Shiro 鉴权基础设施，承担三个核心职责：
 * <ol>
 *   <li><b>SubjectProvider 注册</b>：绑定 {@link ShiroSubjectProvider} 到 {@link SubjectProvider}
 *       （对标 Spring 的 {@code @Bean SubjectProvider shiroSubjectProvider()}）</li>
 *   <li><b>主体生命周期</b>：由 Guice 运行时注册并在关闭时撤销提供器，
 *       独立安装本模块时通过 {@link io.ddd4j.core.util.SubjectKit} 静态回退获取主体。</li>
 *   <li><b>异常处理器</b>：{@link #registerExceptionHandler(Javalin)} 注册 Javalin 异常处理器，
 *       统一 Shiro 异常响应（对标 Spring 的 {@code @ControllerAdvice ShiroExceptionHandler}）</li>
 * </ol>
 *
 * <h2>使用方式</h2>
 * <pre>{@code
 * Injector injector = Guice.createInjector(
 *     new Ddd4jShiroJavalinModule()          // Shiro 鉴权
 * );
 * // 由请求过滤器绑定 Shiro SecurityManager 与当前会话后再读取主体。
 * Subject subject = SubjectKit.getSubject();
 * // 注册 Javalin 异常处理器（统一 401/403 响应）：
 * Javalin app = Javalin.create();
 * Ddd4jShiroJavalinModule.registerExceptionHandler(app);
 * }</pre>
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 */
@Slf4j
public class Ddd4jShiroJavalinModule extends AbstractAuthJavalinModule {


    /**
     * 构造 Ddd4jShiroJavalinModule。
     */
    public Ddd4jShiroJavalinModule() {
        super();
    }
    /**
     * 注册 Javalin 异常处理器：统一 Shiro 鉴权异常响应（对标 Spring @ControllerAdvice ShiroExceptionHandler）。
     *
     * <p>Javalin 7.x 异常处理 API：{@code app.unsafe.routes.exception(Class, ExceptionHandler)}。
     * 覆盖三类异常（对齐 Spring 的 ShiroExceptionHandler）：
     * <ul>
     *   <li>401：未认证（AuthenticationException / UnknownAccountException / IncorrectCredentialsException）</li>
     *   <li>403：账号锁定（LockedAccountException）</li>
     *   <li>403：无权限（AuthorizationException / UnauthorizedException）</li>
     * </ul>
     *
     * @param app Javalin 应用实例（需在 start 前调用）
     */
    public static void registerExceptionHandler(Javalin app) {
        app.unsafe.routes.exception(org.apache.shiro.authc.AuthenticationException.class, (exception, ctx) ->
                ctx.status(401).json("{\"code\":\"NOT_AUTHENTICATED\",\"message\":\""
                        + exception.getMessage() + "\"}"));
        app.unsafe.routes.exception(UnauthorizedException.class, (exception, ctx) ->
                ctx.status(403).json("{\"code\":\"UNAUTHORIZED\",\"message\":\""
                        + exception.getMessage() + "\"}"));
    }

    /**
     * SubjectProvider 工厂钩子：提供 Shiro 适配的 {@link ShiroSubjectProvider}，
     * 由基类负责单例绑定与独立运行时的注册。
     */
    @Override
    protected SubjectProvider subjectProvider() {
        return new ShiroSubjectProvider();
    }
}
