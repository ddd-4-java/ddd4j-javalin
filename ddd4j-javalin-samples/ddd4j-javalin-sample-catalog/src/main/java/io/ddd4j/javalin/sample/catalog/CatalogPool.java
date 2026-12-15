package io.ddd4j.javalin.sample.catalog;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.ddd4j.core.health.ReadinessResult;
import io.ddd4j.javalin.core.lifecycle.JavalinLifecycleParticipant;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Objects;
import java.util.ServiceLoader;

/** 宿主拥有连接池。交易与商品维护共享同一个专用库。 */
final class CatalogPool implements JavalinLifecycleParticipant {
    private static final String NAME = "catalog-mysql";
    private final HikariConfig config = new HikariConfig();
    private HikariDataSource pool;
    private volatile CatalogStore store;

    CatalogStore openStore(String name) {
        switch (name) {
            case "jpa":
                store = new JpaCatalogStore(dataSource());
                break;
            case "r2dbc":
                store = new R2dbcCatalogStore(config.getJdbcUrl(), config.getUsername(), config.getPassword());
                break;
            case "panache":
                store = ServiceLoader.load(CatalogStore.class).findFirst().orElseThrow(() ->
                        new IllegalStateException("Panache 需要从增强后的 Quarkus 示例启动"));
                break;
            default:
                throw new IllegalArgumentException("CATALOG_STORE 必须为 jpa、panache 或 r2dbc");
        }
        if (!storeReady()) {
            throw new IllegalStateException("所选商品维护存储不可用");
        }
        return store;
    }

    // 探测的是所选后端的真实连接与表可见性。仅启动及健康检查线程等待，不阻塞响应式请求链。
    private boolean storeReady() {
        CatalogStore active = store;
        if (Objects.isNull(active)) {
            return true;
        }
        try {
            return active.execute(sql -> sql.query("SELECT COUNT(*) FROM goods_spu WHERE 1=0"))
                    .map(rows -> rows.size() == 1).timeout(Duration.ofSeconds(3)).toFuture().join();
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    CatalogPool(String url, String username, String password) {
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
        config.validate();
    }

    @Override
    public void start() {
        pool = new HikariDataSource(config);
    }

    HikariDataSource dataSource() {
        return Objects.requireNonNull(pool, "商品交易连接池未启动");
    }

    @Override
    public ReadinessResult readiness() {
        if (Objects.nonNull(pool) && !pool.isClosed()) {
            try (Connection connection = pool.getConnection()) {
                if (!connection.isValid(1)) {
                    return ReadinessResult.unavailable(NAME, "连接不可用");
                }
            } catch (SQLException unavailable) {
                // 健康接口不输出 JDBC 地址、用户名或驱动错误。
                return ReadinessResult.unavailable(NAME, "连接不可用");
            }
            return storeReady() ? ReadinessResult.ready(NAME)
                    : ReadinessResult.unavailable(NAME, "商品维护存储不可用");
        }
        return ReadinessResult.unavailable(NAME, "连接池未就绪");
    }

    @Override
    public void close() {
        try {
            if (Objects.nonNull(store)) {
                store.close();
                store = null;
            }
        } finally {
            if (Objects.nonNull(pool)) {
                pool.close();
                pool = null;
            }
        }
    }
}
