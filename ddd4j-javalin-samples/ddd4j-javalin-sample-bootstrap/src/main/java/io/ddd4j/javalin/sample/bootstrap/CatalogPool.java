package io.ddd4j.javalin.sample.bootstrap;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.ddd4j.core.ddd.event.DomainEventPublisher;
import io.ddd4j.core.health.ReadinessResult;
import io.ddd4j.javalin.core.lifecycle.JavalinLifecycleParticipant;
import io.ddd4j.javalin.sample.adapter.http.endpoint.CatalogApi;
import io.ddd4j.javalin.sample.domain.trade.repository.ReactiveTradeSession;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Objects;

/** 宿主拥有连接池。交易与商品维护共享同一个专用库。 */
final class CatalogPool implements JavalinLifecycleParticipant {
    private static final String NAME = "catalog-mysql";
    private final HikariConfig config = new HikariConfig();
    private HikariDataSource pool;
    private volatile CatalogApi catalog;
    private final ReactiveTradeSession reactive;

    CatalogPool(ReactiveTradeSession reactive) {
        this.reactive = Objects.requireNonNull(reactive);
    }

    CatalogApi open(DomainEventPublisher publisher) {
        catalog = CatalogRuntime.start(dataSource(), publisher);
        return catalog;
    }

    ReactiveTradeSession reactive() {
        return reactive;
    }

    // 就绪和启动探测独立于请求链。触发首次订阅时的固定脚本初始化和真实表查询。
    private boolean available() {
        try {
            return reactive.execute("readiness", (goods, orders) ->
                    goods.findByCode("__probe__").thenReturn(true))
                    .timeout(Duration.ofSeconds(5)).toFuture().join();
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    CatalogPool(String url, String username, String password) {
        reactive = null;
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);
        config.setMaximumPoolSize(6);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(2000);
        config.setValidationTimeout(1000);
    }

    @Override
    public int order() {
        return 10;
    }

    @Override
    public void validate() {
        if (Objects.isNull(reactive)) {
            config.validate();
        }
    }

    @Override
    public void start() {
        if (Objects.isNull(reactive)) {
            pool = new HikariDataSource(config);
        } else if (!available()) {
            throw new IllegalStateException("R2DBC 商品交易库未就绪");
        }
    }

    HikariDataSource dataSource() {
        return Objects.requireNonNull(pool, "商品交易连接池未启动");
    }

    @Override
    public ReadinessResult readiness() {
        if (Objects.nonNull(reactive)) {
            return available() ? ReadinessResult.ready(NAME) : ReadinessResult.unavailable(NAME, "响应式交易库不可用");
        }
        if (Objects.nonNull(pool) && !pool.isClosed()) {
            try (Connection connection = pool.getConnection()) {
                if (!connection.isValid(1)) {
                    return ReadinessResult.unavailable(NAME, "连接不可用");
                }
            } catch (SQLException unavailable) {
                // 健康接口不输出 JDBC 地址、用户名或驱动错误。
                return ReadinessResult.unavailable(NAME, "连接不可用");
            }
            return ReadinessResult.ready(NAME);
        }
        return ReadinessResult.unavailable(NAME, "连接池未就绪");
    }

    @Override
    public void close() {
        try {
            if (Objects.nonNull(catalog)) {
                catalog.close();
                catalog = null;
            }
        } finally {
            if (Objects.nonNull(pool)) {
                pool.close();
                pool = null;
            }
        }
    }
}
