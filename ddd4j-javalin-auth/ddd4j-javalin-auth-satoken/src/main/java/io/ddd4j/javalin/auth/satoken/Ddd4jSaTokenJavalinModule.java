package io.ddd4j.javalin.auth.satoken;

import cn.dev33.satoken.config.SaTokenConfig;
import cn.dev33.satoken.context.SaTokenContext;
import cn.dev33.satoken.context.SaTokenContextForThreadLocal;
import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.json.SaJsonTemplate;
import cn.dev33.satoken.servlet.model.SaRequestForServlet;
import cn.dev33.satoken.servlet.model.SaResponseForServlet;
import cn.dev33.satoken.servlet.model.SaStorageForServlet;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.strategy.SaAnnotationStrategy;
import com.google.inject.Binding;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.multibindings.Multibinder;
import io.ddd4j.auth.satoken.config.SaTokenRuntimeRegistration;
import io.ddd4j.auth.satoken.config.SaTokenSecurityProperties;
import io.ddd4j.auth.satoken.handler.SaInternalCheckHandler;
import io.ddd4j.auth.satoken.handler.SaMixCheckLoginHandler;
import io.ddd4j.auth.satoken.subject.SaTokenSubjectProvider;
import io.ddd4j.core.api.ApiCode;
import io.ddd4j.core.api.R;
import io.ddd4j.core.exception.AuthenticationException;
import io.ddd4j.core.exception.AuthorizationException;
import io.ddd4j.core.subject.SubjectDataProvider;
import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.javalin.auth.AbstractAuthJavalinModule;
import io.ddd4j.javalin.web.JavalinConfigCustomizer;
import io.javalin.Javalin;
import io.javalin.config.JavalinConfig;
import io.javalin.router.JavalinDefaultRoutingApi;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.eclipse.jetty.ee10.servlet.FilterHolder;

import java.util.EnumSet;
import java.util.Objects;

/**
 * 通过 Guice 注册 Ddd4j 主体，并将真实 Javalin 请求接入 Sa-Token。
 */
public class Ddd4jSaTokenJavalinModule extends AbstractAuthJavalinModule {

    /**
     * 创建供普通 Javalin 应用或脚手架使用的 Guice 模块。
     */
    public Ddd4jSaTokenJavalinModule() {
    }

    /**
     * 在 Javalin 创建回调中注册 Servlet 请求上下文、会话配置、权限桥和 HTTP 异常映射。
     *
     * @param config 当前应用的 Javalin 配置
     * @param injector 已安装本模块的 Guice 容器，可显式绑定 Sa-Token 组件
     */
    public static void install(JavalinConfig config, Injector injector) {
        SaTokenContext context = new SaTokenContextForThreadLocal();
        SaTokenRuntimeRegistration runtime = SaTokenRuntimeRegistration.builder()
                .context(context)
                .nativeConfig(bound(injector, SaTokenConfig.class))
                .security(bound(injector, SaTokenSecurityProperties.class))
                .customLogic(bound(injector, StpLogic.class))
                .customPermissions(bound(injector, StpInterface.class))
                .subjectData(bound(injector, SubjectDataProvider.class))
                .dao(bound(injector, SaTokenDao.class))
                .jsonTemplate(bound(injector, SaJsonTemplate.class))
                .build();

        config.jetty.modifyServletContextHandler(handler -> {
            Filter filter = (request, response, chain) -> {
                HttpServletRequest httpRequest = (HttpServletRequest) request;
                context.setContext(new SaRequestForServlet(httpRequest),
                        new SaResponseForServlet((HttpServletResponse) response), new SaStorageForServlet(httpRequest));
                try {
                    chain.doFilter(request, response);
                } finally {
                    context.clearContext();
                }
            };
            FilterHolder holder = new FilterHolder(filter);
            holder.setAsyncSupported(true);
            handler.addFilter(holder, "/*", EnumSet.of(DispatcherType.REQUEST, DispatcherType.ASYNC));
        });
        config.events.serverStarting(runtime::start);
        config.events.serverStartFailed(runtime::close);
        config.events.serverStopped(runtime::close);
        registerExceptionHandler(config.routes);
    }

    private static <T> T bound(Injector injector, Class<T> type) {
        Binding<T> binding = injector.getExistingBinding(Key.get(type));
        return Objects.isNull(binding) ? null : binding.getProvider().get();
    }

    /**
     * 为已自行安装请求上下文的应用注册鉴权异常处理。
     *
     * @param app Javalin 应用实例
     */
    public static void registerExceptionHandler(Javalin app) {
        registerExceptionHandler(app.unsafe.routes);
    }

    private static void registerExceptionHandler(JavalinDefaultRoutingApi routes) {
        routes.exception(NotLoginException.class, (exception, ctx) ->
                ctx.status(401).json(R.of(exception.getCode(), ApiCode.UNAUTHORIZED.getDesc())));
        routes.exception(NotPermissionException.class, (exception, ctx) ->
                ctx.status(403).json(R.of(exception.getCode(), exception.getMessage())));
        routes.exception(NotRoleException.class, (exception, ctx) ->
                ctx.status(403).json(R.of(exception.getCode(), exception.getMessage())));
        routes.exception(AuthenticationException.class, (exception, ctx) ->
                ctx.status(401).json(R.of(ApiCode.UNAUTHORIZED)));
        routes.exception(AuthorizationException.class, (exception, ctx) ->
                ctx.status(403).json(R.of(ApiCode.FORBIDDEN)));
    }

    @Override
    protected SubjectProvider subjectProvider() {
        return new SaTokenSubjectProvider();
    }

    @Override
    protected void configureModule() {
        Multibinder.newSetBinder(binder(), JavalinConfigCustomizer.class)
                .addBinding().toInstance(Ddd4jSaTokenJavalinModule::install);
        SaMixCheckLoginHandler mixCheckLoginHandler = new SaMixCheckLoginHandler();
        SaInternalCheckHandler internalCheckHandler = new SaInternalCheckHandler();
        bind(SaMixCheckLoginHandler.class).toInstance(mixCheckLoginHandler);
        bind(SaInternalCheckHandler.class).toInstance(internalCheckHandler);
        SaAnnotationStrategy.instance.registerAnnotationHandler(mixCheckLoginHandler);
        SaAnnotationStrategy.instance.registerAnnotationHandler(internalCheckHandler);
    }
}
