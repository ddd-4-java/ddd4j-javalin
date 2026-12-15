package io.ddd4j.javalin.sample.mybatistc;

import com.google.inject.Module;
import com.google.inject.multibindings.Multibinder;
import io.ddd4j.javalin.data.mybatis.Ddd4jMybatisJavalinModule;
import io.ddd4j.javalin.web.Ddd4jJavalinApplication;
import io.ddd4j.javalin.web.Ddd4jJavalinProperties;
import io.ddd4j.javalin.web.Ddd4jJavalinPropertiesLoader;
import io.ddd4j.javalin.web.JavalinConfigCustomizer;
import io.ddd4j.kit.lang.StrKit;
import io.javalin.Javalin;
import io.javalin.http.BadRequestResponse;
import io.javalin.http.Context;
import io.javalin.http.NotFoundResponse;
import io.javalin.router.JavalinDefaultRoutingApi;

import javax.sql.DataSource;
import java.util.Objects;

/**
 * 用 Testcontainers 的临时用户表演示 MyBatis-Plus 聚合仓储。仅供本机测试，
 * 仅测试类路径配置免登录。调用方在停止 Javalin 后关闭数据源。
 */
public final class MybatisTestcontainersApplication {

    private MybatisTestcontainersApplication() {
    }

    /**
     * 启动示例应用：以 Testcontainers 数据源装配 MyBatis 模块并启动 Javalin。
     *
     * @param dataSource 测试容器提供的数据源
     * @param args 传给 {@link Ddd4jJavalinApplication#run(String[], String, com.google.inject.Module...)} 的启动参数
     * @return 已启动的 Javalin 实例
     */
    public static Javalin run(DataSource dataSource, String... args) {
        Ddd4jMybatisJavalinModule mybatisModule = new Ddd4jMybatisJavalinModule(dataSource)
                .bindRepository(UserAccountRepository.class, SampleUserMapper.class);
        Module http = binder -> Multibinder.newSetBinder(binder, JavalinConfigCustomizer.class)
                .addBinding().toInstance((config, injector) ->
                        config.router.mount(api -> routes(api, injector.getInstance(UserAccountRepository.class))));
        Ddd4jJavalinProperties properties = Ddd4jJavalinPropertiesLoader.load(args);
        properties.setHost("127.0.0.1");
        return Ddd4jJavalinApplication.run(properties, args, "io.ddd4j.javalin.sample.mybatistc", mybatisModule, http);
    }

    private static void routes(JavalinDefaultRoutingApi routes, UserAccountRepository users) {
        routes.post("/users", ctx -> {
            UserAccount account = new UserAccount();
            applyProfile(ctx, account);
            ctx.status(201).json(snapshot(users.save(account)));
        });
        routes.get("/users", ctx -> {
            String username = ctx.queryParam("username");
            if (StrKit.isBlank(username) || username.length() > 100) {
                throw new BadRequestResponse("请按完整用户名查询");
            }
            ctx.json(users.findList(new SampleUserQuery(username)).stream()
                    .map(MybatisTestcontainersApplication::snapshot).toList());
        });
        routes.get("/users/{id}", ctx -> ctx.json(snapshot(load(ctx, users))));
        routes.put("/users/{id}", ctx -> {
            UserAccount account = load(ctx, users);
            applyProfile(ctx, account);
            ctx.json(snapshot(users.updateById(account)));
        });
        routes.delete("/users/{id}", ctx -> {
            users.deleteById(load(ctx, users).id());
            ctx.status(204);
        });
    }

    private static UserAccount load(Context ctx, UserAccountRepository users) {
        Long id = ctx.pathParamAsClass("id", Long.class).check(value -> value > 0, "用户标识必须为正数").get();
        return users.findById(id).orElseThrow(NotFoundResponse::new);
    }

    private static void applyProfile(Context ctx, UserAccount account) {
        SampleUser input = ctx.bodyAsClass(SampleUser.class);
        if (Objects.isNull(input) || (Objects.nonNull(input.id()) && !input.id().equals(account.id()))) {
            throw new BadRequestResponse("请勿指定其他用户标识");
        }
        try {
            account.changeProfile(input.username(), input.email());
        } catch (IllegalArgumentException invalid) {
            throw new BadRequestResponse(invalid.getMessage());
        }
    }

    private static SampleUser snapshot(UserAccount account) {
        return SampleUser.of(account.id(), account.getUsername(), account.getEmail());
    }
}
