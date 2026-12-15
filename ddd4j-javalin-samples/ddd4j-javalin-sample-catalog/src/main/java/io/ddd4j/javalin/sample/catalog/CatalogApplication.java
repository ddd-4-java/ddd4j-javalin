package io.ddd4j.javalin.sample.catalog;

import cn.dev33.satoken.config.SaTokenConfig;
import com.google.common.eventbus.EventBus;
import com.google.common.eventbus.Subscribe;
import com.google.inject.AbstractModule;
import com.google.inject.Injector;
import com.google.inject.multibindings.Multibinder;
import io.ddd4j.auth.satoken.config.SaTokenSecurityProperties;
import io.ddd4j.core.ddd.event.DomainEvent;
import io.ddd4j.core.ddd.event.DomainEventPublisher;
import io.ddd4j.core.subject.SubjectDataProvider;
import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.guice.command.javalin.JavalinCommandBus;
import io.ddd4j.javalin.auth.satoken.Ddd4jSaTokenJavalinModule;
import io.ddd4j.javalin.auth.shiro.Ddd4jShiroJavalinModule;
import io.ddd4j.javalin.core.lifecycle.JavalinLifecycleParticipant;
import io.ddd4j.javalin.data.datascope.Ddd4jDataScopeJavalinModule;
import io.ddd4j.javalin.web.Ddd4jJavalinApplication;
import io.ddd4j.javalin.web.Ddd4jJavalinProperties;
import io.ddd4j.javalin.web.JavalinConfigCustomizer;
import io.ddd4j.kit.lang.StrKit;
import io.ddd4j.sample.order.adapter.http.CatalogApi;
import io.ddd4j.sample.order.adapter.http.CatalogCqrs;
import io.ddd4j.sample.order.adapter.http.CatalogEndpoints;
import io.ddd4j.sample.order.start.TradeEventLog;
import io.ddd4j.web.core.auth.AuthenticationMode;
import io.javalin.Javalin;
import io.javalin.config.JavalinConfig;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * 本地商品交易入口。Javalin 管理 HTTP 生命周期，共享运行时管理 MyBatis 事务与领域事件。
 * 仅连接本机独立演示库，首次启动会创建缺失的交易表。
 */
public final class CatalogApplication extends AbstractModule {
    private enum Mode {
        PLAIN, CQRS, SATOKEN, SHIRO
    }

    private static final Pattern LOCAL_DATABASE = Pattern.compile(
            "jdbc:mysql://(?:localhost|127\\.0\\.0\\.1)(?::[0-9]{1,5})?/ddd4j_catalog(?:\\?[^#]*)?");
    private final Mode mode;
    private final CatalogPool pool;
    private final String store;
    private final CatalogAccounts accounts;
    private final Consumer<EventBus> subscribers;

    private CatalogApplication(Mode mode, Map<String, String> env, Consumer<EventBus> subscribers) {
        this.mode = mode;
        this.subscribers = subscribers;
        String url = required(env, "CATALOG_JDBC_URL");
        if (!LOCAL_DATABASE.matcher(url).matches()) {
            throw new IllegalArgumentException("CATALOG_JDBC_URL 必须指向本机专用 MySQL 库 ddd4j_catalog");
        }
        store = env.getOrDefault("CATALOG_STORE", "jpa");
        if (!Set.of("jpa", "r2dbc", "panache").contains(store)) {
            throw new IllegalArgumentException("CATALOG_STORE 必须为 jpa、panache 或 r2dbc");
        }
        pool = new CatalogPool(url, required(env, "CATALOG_DB_USER"), required(env, "CATALOG_DB_PASSWORD"));
        accounts = mode == Mode.SATOKEN || mode == Mode.SHIRO
                ? new CatalogAccounts(required(env, "CATALOG_WRITER_PASSWORD"), required(env, "CATALOG_READER_PASSWORD"))
                : null;
    }

    /**
     * 启动单个示例进程。未指定模式和端口时使用 plain 和 7070。
     *
     * @param args 模式 plain、cqrs、satoken 或 shiro，第二个参数是可选的本地端口
     */
    public static void main(String[] args) {
        start(args, System.getenv());
    }

    /**
     * 在宿主生命周期内启动 HTTP 服务。
     * @param args 运行模式和端口
     * @param env 专用演示库及会话设置
     * @return 需由宿主关闭的服务
     */
    public static Javalin start(String[] args, Map<String, String> env) {
        return start(args, env, bus -> bus.register(new EventLog()));
    }

    static Javalin start(String[] args, Map<String, String> env, Consumer<EventBus> subscribers) {
        Mode mode;
        try {
            mode = args.length == 0 ? Mode.PLAIN : Mode.valueOf(args[0].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException failure) {
            throw new IllegalArgumentException("mode 必须为 plain、cqrs、satoken 或 shiro", failure);
        }
        if (args.length > 2 || (args.length == 2 && !args[1].matches("[0-9]{1,5}"))) {
            throw new IllegalArgumentException("用法为 [mode] [port]");
        }
        int port = args.length < 2 ? 7070 : Integer.parseInt(args[1]);
        if (port > 65535) {
            throw new IllegalArgumentException("port 必须在 0 到 65535 之间");
        }
        Ddd4jJavalinProperties properties = new Ddd4jJavalinProperties();
        properties.setPort(port);
        properties.setHost("127.0.0.1");
        // 认证示例使用引擎自己的会话。默认请求生命周期和幂等策略仍由宿主安装。
        properties.setDefaultAuthenticationMode(AuthenticationMode.DISABLED);
        return Ddd4jJavalinApplication.run(properties, new String[0], "",
                new CatalogApplication(mode, env, subscribers));
    }

    private static String required(Map<String, String> env, String key) {
        String value = env.get(key);
        if (StrKit.isBlank(value)) {
            throw new IllegalArgumentException("缺少环境变量 " + key);
        }
        return value;
    }

    @Override
    protected void configure() {
        Multibinder.newSetBinder(binder(), JavalinLifecycleParticipant.class).addBinding().toInstance(pool);
        if (mode == Mode.SATOKEN) {
            install(new Ddd4jSaTokenJavalinModule(true));
            install(new Ddd4jDataScopeJavalinModule());
            SaTokenSecurityProperties security = new SaTokenSecurityProperties();
            security.setTokenNamespace("catalog");
            security.setTokenTtlSeconds(1800);
            bind(SaTokenSecurityProperties.class).toInstance(security);
            bind(SaTokenConfig.class).toInstance(new SaTokenConfig().setTokenPrefix("Bearer")
                    .setIsReadBody(false).setIsReadCookie(false).setIsPrint(false));
            bind(SubjectDataProvider.class).toInstance(accounts);
        } else if (mode == Mode.SHIRO) {
            install(new Ddd4jShiroJavalinModule());
        }
        Multibinder.newSetBinder(binder(), JavalinConfigCustomizer.class).addBinding().toInstance(this::routes);
    }

    private void routes(JavalinConfig config, Injector injector) {
        subscribers.accept(injector.getInstance(EventBus.class));
        CatalogApi api = StockTransactions.create(pool.dataSource(), injector.getInstance(DomainEventPublisher.class));
        CatalogEndpoints endpoints = mode == Mode.CQRS
                ? new CatalogCqrs(api, JavalinCommandBus.create(List.of(CatalogCqrs.executor(api)))) : api;
        CatalogAuthentication authentication = Objects.isNull(accounts) ? null
                : new CatalogAuthentication(accounts, injector.getInstance(SubjectProvider.class), mode == Mode.SHIRO);
        new CatalogRoutes(endpoints, authentication, pool.openStore(store)).register(config);
    }

    private static final class EventLog {
        @Subscribe
        public void accept(DomainEvent<?> event) {
            TradeEventLog.accept(event);
        }
    }
}
