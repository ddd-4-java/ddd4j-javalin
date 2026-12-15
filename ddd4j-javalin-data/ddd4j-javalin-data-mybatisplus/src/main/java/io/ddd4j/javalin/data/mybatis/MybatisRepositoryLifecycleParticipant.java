package io.ddd4j.javalin.data.mybatis;

import com.google.inject.Inject;
import com.google.inject.Injector;
import io.ddd4j.core.health.ReadinessResult;
import io.ddd4j.javalin.core.lifecycle.JavalinLifecycleParticipant;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionManager;

import java.util.Objects;

/**
 * 初始化仓储映射并释放宿主独占的会话，线程事务交由开启会话的调用方关闭。
 */
public final class MybatisRepositoryLifecycleParticipant implements JavalinLifecycleParticipant {

    private final Injector injector;
    private final Ddd4jMybatisJavalinModule module;
    private boolean started;
    private boolean closed;

    /**
     * Guice 生产构造器。
     *
     * @param injector Guice 注入器，用于获取 {@link SqlSession} 并实例化 Repository
     * @param module   已声明 Mapper 与 Repository 绑定的 MyBatis 装配模块
     * @throws NullPointerException 任一参数为 {@code null} 时抛出
     */
    @Inject
    public MybatisRepositoryLifecycleParticipant(Injector injector, Ddd4jMybatisJavalinModule module) {
        this.injector = Objects.requireNonNull(injector, "injector must not be null");
        this.module = Objects.requireNonNull(module, "module must not be null");
    }

    @Override
    public int order() {
        return 100;
    }

    @Override
    public void validate() {
        // Guice 已在创建参与者时验证 Injector 与 Module 依赖。
    }

    @Override
    public synchronized void start() {
        if (started) {
            return;
        }
        module.initRepositories(injector);
        started = true;
    }

    @Override
    public synchronized ReadinessResult readiness() {
        return started && !closed
                ? ReadinessResult.ready("data:mybatis")
                : ReadinessResult.unavailable("data:mybatis", "not initialized");
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        if (started) {
            SqlSession session = injector.getInstance(SqlSession.class);
            // 管理器按线程持有事务。无事务时 close 会抛错，有事务时会误关调用方的会话。
            if (!(session instanceof SqlSessionManager)) {
                session.close();
            }
        }
        closed = true;
        started = false;
    }
}
