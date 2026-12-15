package io.ddd4j.javalin.sample.catalog;

import io.ddd4j.data.panache.transaction.PanacheTransactions;
import io.quarkus.arc.Arc;
import io.quarkus.arc.Unremovable;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.runtime.StartupEvent;
import io.javalin.Javalin;
import javax.enterprise.context.ApplicationScoped;
import javax.enterprise.event.Observes;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EntityManager;
import javax.persistence.Id;
import javax.persistence.LockModeType;
import javax.persistence.Table;
import org.eclipse.microprofile.config.ConfigProvider;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/** 由 Quarkus 增强的 Panache 仓储提供事务范围内的实体管理器，HTTP 继续由 Javalin 接管。 */
public final class PanacheCatalogStore implements CatalogStore {
    /** 供 ServiceLoader 在增强应用启动时创建。 */
    public PanacheCatalogStore() {
    }

    @Override
    public <T> Mono<T> execute(Function<Sql, Mono<T>> work) {
        return Mono.fromCallable(() -> PanacheTransactions.requiringNew(() -> {
            Products products = Arc.container().instance(Products.class).get();
            EntityManager manager = products.getEntityManager();
            PanacheTransactions.requireJoined(manager, "商品仓储必须加入 JTA 事务");
            return CatalogStore.synchronous(new JpaSql(manager.unwrap(org.hibernate.Session.class), products::lockProduct), work);
        }));
    }

    /** 维护事务锁定的商品行，明细由同一事务内的参数化查询返回。 */
    @Entity
    @Table(name = "goods_spu")
    public static class Product {
        /** 供持久化提供者还原商品行。 */
        public Product() {
        }

        /** 商品主键。 */
        @Id
        public Long id;
        /** 商品所属租户。 */
        @Column(name = "tenant_id")
        public String tenantId;
        /** 租户内商品编码。 */
        @Column(name = "spu_code")
        public String code;
        /** 逻辑删除标记。 */
        public int deleted;
    }

    /** 通过 CDI 获取的 Panache 仓储。 */
    @ApplicationScoped
    @Unremovable
    public static class Products implements PanacheRepositoryBase<Product, Long> {
        /** 供 CDI 创建仓储代理。 */
        public Products() {
        }

        Long lockProduct(String tenant, String code) {
            Product product = find("tenantId = ?1 and code = ?2 and deleted = 0", tenant, code)
                    .withLock(LockModeType.PESSIMISTIC_WRITE).firstResult();
            return Objects.isNull(product) ? null : product.id;
        }
    }

    /** 将 Javalin 的启动和关闭绑定到 Quarkus 生命周期。 */
    @ApplicationScoped
    public static class Server {
        /** 供 CDI 创建生命周期观察器。 */
        public Server() {
        }

        private Javalin app;

        void start(@Observes StartupEvent event) {
            Map<String, String> env = System.getenv();
            if (!"panache".equals(env.get("CATALOG_STORE"))) {
                throw new IllegalArgumentException("增强应用只接受 CATALOG_STORE=panache");
            }
            String url = ConfigProvider.getConfig().getValue("quarkus.datasource.jdbc.url", String.class);
            if (!url.equals(env.get("CATALOG_JDBC_URL"))) {
                throw new IllegalArgumentException("Panache 和交易必须使用同一专用演示库");
            }
            String mode = env.getOrDefault("CATALOG_MODE", "plain");
            String port = env.getOrDefault("CATALOG_PORT", "7070");
            app = CatalogApplication.start(new String[]{mode, port}, env);
        }

        void stop(@Observes ShutdownEvent event) {
            if (Objects.nonNull(app)) {
                app.stop();
            }
        }
    }
}
