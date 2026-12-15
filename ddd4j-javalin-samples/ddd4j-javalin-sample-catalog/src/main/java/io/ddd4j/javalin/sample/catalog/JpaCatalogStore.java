package io.ddd4j.javalin.sample.catalog;

import io.ddd4j.javalin.data.jpa.JpaTransactionTemplate;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.LockModeType;
import org.hibernate.cfg.Configuration;
import reactor.core.publisher.Mono;

import javax.sql.DataSource;
import java.util.function.Function;

/** 与交易端共用受宿主管理的 DataSource，实体管理器由 DDD4J 的事务模板负责。 */
final class JpaCatalogStore implements CatalogStore {
    private final EntityManagerFactory factory;
    private final JpaTransactionTemplate transactions;

    JpaCatalogStore(DataSource source) {
        Configuration config = new Configuration();
        config.getProperties().put("hibernate.connection.datasource", source);
        config.setProperty("hibernate.hbm2ddl.auto", "none");
        config.addAnnotatedClass(CatalogProduct.class);
        factory = config.buildSessionFactory();
        transactions = new JpaTransactionTemplate(factory);
    }

    @Override
    public <T> Mono<T> execute(Function<Sql, Mono<T>> work) {
        return Mono.fromCallable(() -> transactions.execute(manager -> {
            JpaSql sql = new JpaSql(manager.unwrap(org.hibernate.Session.class), (tenant, code) -> manager.createQuery(
                            "SELECT p FROM CatalogProduct p WHERE p.tenantId=:tenant AND p.code=:code AND p.deleted=0",
                            CatalogProduct.class)
                    .setParameter("tenant", tenant).setParameter("code", code)
                    .setLockMode(LockModeType.PESSIMISTIC_WRITE).getResultList()
                    .stream().findFirst().map(CatalogProduct::id).orElse(null));
            return CatalogStore.synchronous(sql, work);
        }));
    }

    @Override
    public void close() {
        factory.close();
    }
}
