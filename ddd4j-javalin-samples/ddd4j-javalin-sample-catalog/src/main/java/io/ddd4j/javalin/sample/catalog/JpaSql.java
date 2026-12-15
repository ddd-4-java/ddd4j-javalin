package io.ddd4j.javalin.sample.catalog;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

/** 对现有四表执行绑定参数的原生查询，父记录分页后再连接明细。 */
public final class JpaSql implements CatalogStore.Sql {
    private final EntityManager manager;
    private final BiFunction<String, String, Long> lock;

    /**
     * 使用已进入宿主事务的实体管理器。
     * @param manager 本次事务的实体管理器
     * @param lock 以 JPA 或 Panache 取得排他锁的查询
     */
    public JpaSql(EntityManager manager, BiFunction<String, String, Long> lock) {
        this.manager = manager;
        this.lock = lock;
    }

    @Override
    public Mono<Long> lockProduct(String tenant, String code) {
        return Mono.fromCallable(() -> lock.apply(tenant, code));
    }

    private Query bind(String sql, Object[] args) {
        Query query = manager.createNativeQuery(sql);
        for (int index = 0; index < args.length; index++) {
            query.setParameter(index + 1, args[index]);
        }
        return query;
    }

    @Override
    public Mono<List<Object[]>> query(String sql, Object... args) {
        return Mono.fromCallable(() -> {
            List<Object[]> rows = new ArrayList<>();
            for (Object row : bind(sql, args).getResultList()) {
                rows.add(row instanceof Object[] ? (Object[]) row : new Object[]{row});
            }
            return rows;
        });
    }

    @Override
    public Mono<Integer> change(String sql, Object... args) {
        return Mono.fromCallable(() -> bind(sql, args).executeUpdate());
    }
}
