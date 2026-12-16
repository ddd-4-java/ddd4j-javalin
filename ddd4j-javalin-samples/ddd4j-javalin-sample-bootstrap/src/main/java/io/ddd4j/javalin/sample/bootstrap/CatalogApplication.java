package io.ddd4j.javalin.sample.bootstrap;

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
import io.ddd4j.javalin.sample.adapter.http.endpoint.CatalogApi;
import io.ddd4j.javalin.sample.adapter.http.endpoint.CatalogCqrs;
import io.ddd4j.javalin.sample.adapter.http.endpoint.CatalogEndpoints;
import io.ddd4j.javalin.sample.adapter.http.endpoint.ReactiveCatalogApi;
import io.ddd4j.javalin.sample.adapter.http.javalin.JavalinCatalogRoutes;
import io.ddd4j.javalin.sample.adapter.http.response.Reply;
import io.ddd4j.javalin.sample.domain.trade.repository.ReactiveTradeSession;
import io.ddd4j.javalin.web.Ddd4jJavalinApplication;
import io.ddd4j.javalin.web.Ddd4jJavalinProperties;
import io.ddd4j.javalin.web.JavalinConfigCustomizer;
import io.ddd4j.kit.lang.StrKit;
import io.ddd4j.web.core.auth.AuthenticationMode;
import io.javalin.Javalin;
import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import io.javalin.http.Handler;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeoutException;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * 本地商品交易入口。Javalin 管理 HTTP 生命周期，当前入口选择的仓储管理交易事务，提交成功后发布领域事件。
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
    private final Semaphore capacity = new Semaphore(6);
    private static final Pattern TENANT = Pattern.compile("[A-Za-z0-9_-]{1,32}");
    private CatalogAuthentication auth;

    /** R2DBC 入口自行提供连接工厂，普通入口不加载响应式数据库驱动。 */
    @FunctionalInterface
    public interface Connector {
        /**
         * 创建订阅范围内的事务入口。
         * @param url 已验证的演示库地址
         * @param user 用户名
         * @param password 临时口令
         * @return 每次订阅独立的事务
         */
        ReactiveTradeSession open(String url, String user, String password);
    }
    private final CatalogAccounts accounts;
    private final Consumer<EventBus> subscribers;

    private CatalogApplication(Mode mode, Map<String, String> env, Consumer<EventBus> subscribers, Connector connector) {
        this.mode = mode;
        this.subscribers = subscribers;
        String url = required(env, "CATALOG_JDBC_URL");
        if (!LOCAL_DATABASE.matcher(url).matches()) {
            throw new IllegalArgumentException("CATALOG_JDBC_URL 必须指向本机专用 MySQL 库 ddd4j_catalog");
        }
        String store = env.getOrDefault("CATALOG_STORE", "mybatisplus");
        if (!Set.of("mybatis", "mybatisplus", "jpa", "panache", "r2dbc").contains(store)
                || "r2dbc".equals(store) != Objects.nonNull(connector)) {
            throw new IllegalArgumentException("CATALOG_STORE 与应用入口不匹配");
        }
        String user = required(env, "CATALOG_DB_USER");
        String password = required(env, "CATALOG_DB_PASSWORD");
        pool = Objects.isNull(connector) ? new CatalogPool(url, user, password)
                : new CatalogPool(connector.open(url, user, password));
        accounts = mode == Mode.SATOKEN || mode == Mode.SHIRO
                ? new CatalogAccounts(required(env, "CATALOG_WRITER_PASSWORD"), required(env, "CATALOG_READER_PASSWORD"))
                : null;
    }

    /**
     * 由独立模块选择同步仓储。
     * @param mode 默认运行模式
     * @param store 该模块所选持久化
     * @param args 可选端口
     */
    public static void launch(String mode, String store, String[] args) {
        launch(mode, store, args, null);
    }

    /**
     * 启动独立交易入口，拒绝与运行包不符的存储配置。
     * @param mode 默认运行模式
     * @param store 该模块所选持久化
     * @param args 可选端口
     * @param connector 仅 R2DBC 模块提供
     */
    public static void launch(String mode, String store, String[] args, Connector connector) {
        Map<String, String> env = new HashMap<>(System.getenv());
        if (args.length > 1 || !store.equals(env.getOrDefault("CATALOG_STORE", store))) {
            throw new IllegalArgumentException("核对运行端口和 CATALOG_STORE");
        }
        env.put("CATALOG_STORE", store);
        String port = args.length == 0 ? env.getOrDefault("CATALOG_PORT", "7070") : args[0];
        start(new String[]{resolveMode(mode, env), port}, env,
                bus -> bus.register(new EventLog()), connector);
    }

    static String resolveMode(String entry, Map<String, String> env) {
        String configured = env.getOrDefault("CATALOG_MODE", entry);
        if (!"plain".equals(entry) && !entry.equalsIgnoreCase(configured)) {
            throw new IllegalArgumentException("CATALOG_MODE 不能覆盖专用业务入口");
        }
        return configured;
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
        return start(args, env, subscribers, null);
    }

    static Javalin start(String[] args, Map<String, String> env, Consumer<EventBus> subscribers, Connector connector) {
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
                new CatalogApplication(mode, env, subscribers, connector));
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
        DomainEventPublisher publisher = injector.getInstance(DomainEventPublisher.class);
        if (Objects.nonNull(accounts)) {
            auth = new CatalogAuthentication(accounts, injector.getInstance(SubjectProvider.class), mode == Mode.SHIRO);
            auth.register(config);
        }
        if (Objects.nonNull(pool.reactive())) {
            ReactiveCatalogApi api = ReactiveCatalogRuntime.start(pool.reactive(), publisher);
            ReactiveCatalogApi endpoints = mode == Mode.CQRS
                    ? ReactiveCatalogRuntime.cqrs(api, command -> JavalinCommandBus.create(List.of(command))) : api;
            new JavalinCatalogRoutes<>(endpoints, this::access, this::async,
                    mode == Mode.CQRS ? endpoints::project : null).register(config);
        } else {
            CatalogApi api = pool.open(publisher);
            CatalogCqrs cqrs = mode == Mode.CQRS
                    ? CatalogRuntime.cqrs(api, JavalinCommandBus.create(List.of(CatalogCqrs.executor(api)))) : null;
            CatalogEndpoints endpoints = Objects.nonNull(cqrs) ? cqrs : api;
            new JavalinCatalogRoutes<>(endpoints, this::access, CatalogApplication::respond,
                    Objects.nonNull(cqrs) ? cqrs::project : null).register(config);
        }
    }

    private void async(Context ctx, Mono<Reply> publisher) {
        ctx.future(() -> Mono.defer(() -> {
            if (!capacity.tryAcquire()) {
                return Mono.just(ctx.status(503).result("交易服务繁忙"));
            }
            return publisher.timeout(Duration.ofSeconds(12))
                    .map(result -> respond(ctx, result))
                    .onErrorResume(TimeoutException.class,
                            failure -> Mono.just(ctx.status(503).result("交易服务超时")))
                    .doFinally(signal -> capacity.release());
        }).toFuture());
    }

    private Handler access(boolean write, BiConsumer<String, Context> action) {
        if (Objects.nonNull(auth)) {
            return auth.protectedRoute(write ? CatalogAccounts.WRITE : CatalogAccounts.READ, action);
        }
        return ctx -> {
            List<String> values = Collections.list(ctx.req().getHeaders("X-Tenant-Id"));
            if (values.size() != 1 || !TENANT.matcher(values.get(0)).matches()) {
                ctx.status(400).json(Map.of("error", "请提供唯一有效的 X-Tenant-Id"));
                return;
            }
            action.accept(values.get(0), ctx);
        };
    }

    private static Context respond(Context ctx, Reply reply) {
        return ctx.status(reply.getStatus()).contentType("application/json").result(reply.getBody());
    }

    private static final class EventLog {
        @Subscribe
        public void accept(DomainEvent<?> event) {
            TradeEventLog.accept(event);
        }
    }
}
