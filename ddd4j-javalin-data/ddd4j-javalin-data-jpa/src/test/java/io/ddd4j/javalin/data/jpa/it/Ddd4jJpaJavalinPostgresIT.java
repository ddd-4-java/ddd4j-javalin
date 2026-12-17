package io.ddd4j.javalin.data.jpa.it;

import com.google.inject.Guice;
import com.google.inject.Injector;
import io.ddd4j.javalin.data.jpa.Ddd4jJpaJavalinModule;
import io.ddd4j.javalin.data.jpa.JpaTransactionTemplate;
import io.ddd4j.javalin.core.Ddd4jCoreGuiceModule;
import io.ddd4j.javalin.core.lifecycle.Ddd4jJavalinRuntime;
import io.ddd4j.javalin.testcontainers.JunitJupiterTestContainers;
import io.ddd4j.javalin.testcontainers.database.PostgresTestContainerFixture;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * JPA 与 Postgres 容器集成测试。
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 7.1.x
 */
@Tag("integration")
@JunitJupiterTestContainers
class Ddd4jJpaJavalinPostgresIT {

    @SuppressWarnings("resource")
    // 本套用例会写入或清理表，其他维护线并行构建时必须使用独立数据库。
    private static final PostgreSQLContainer<?> POSTGRES = new PostgresTestContainerFixture().newContainer()
            .withReuse(false);

    @Test
    void shouldCommitRollbackAndCloseEntityManagers() {
        POSTGRES.start();
        EntityManagerFactory factory = null;
        Ddd4jJavalinRuntime runtime = null;
        try {
            Injector injector = Guice.createInjector(Ddd4jCoreGuiceModule.defaults(), new Ddd4jJpaJavalinModule(
                    "ddd4j-javalin-postgres",
                    Map.of("jakarta.persistence.jdbc.url", POSTGRES.getJdbcUrl(),
                            "jakarta.persistence.jdbc.user", POSTGRES.getUsername(),
                            "jakarta.persistence.jdbc.password", POSTGRES.getPassword(),
                            "jakarta.persistence.jdbc.driver", "org.postgresql.Driver",
                            "hibernate.hbm2ddl.auto", "create-drop")));
            runtime = injector.getInstance(Ddd4jJavalinRuntime.class);
            runtime.start();
            factory = injector.getInstance(EntityManagerFactory.class);
            JpaTransactionTemplate transactions = injector.getInstance(JpaTransactionTemplate.class);

            transactions.execute(entityManager -> {
                entityManager.persist(new JpaTransactionRecord("commit", "visible"));
                return null;
            });
            assertThrows(IllegalStateException.class, () -> transactions.execute(entityManager -> {
                entityManager.persist(new JpaTransactionRecord("rollback", "hidden"));
                throw new IllegalStateException("force rollback");
            }));

            assertEquals(1L, count(transactions));
            assertFalse(transactions.hasOpenEntityManager());
            assertEquals(1L, count(transactions));

            try {
                transactions.execute(entityManager -> {
                    entityManager.persist(new JpaTransactionRecord("rollback", "hidden"));
                    throw new IllegalStateException("force rollback");
                });
            } catch (IllegalStateException expected) {
                assertEquals("force rollback", expected.getMessage());
            }
            assertEquals(1L, count(transactions));
            assertFalse(transactions.hasOpenEntityManager());
        } finally {
            if (runtime != null) {
                runtime.close();
            }
            if (factory != null) {
                assertFalse(factory.isOpen());
            }
            POSTGRES.stop();
        }
    }

    private long count(JpaTransactionTemplate transactions) {
        return transactions.execute(entityManager -> entityManager
                .createQuery("select count(r) from JpaTransactionRecord r", Long.class)
                .getSingleResult());
    }
}
