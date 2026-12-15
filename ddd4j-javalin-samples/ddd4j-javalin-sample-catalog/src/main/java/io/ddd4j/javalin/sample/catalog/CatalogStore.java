package io.ddd4j.javalin.sample.catalog;

import reactor.core.publisher.Mono;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/** 一次业务操作复用同一事务和连接。SQL 使用位置参数，禁止把 HTTP 内容拼进语句。 */
public interface CatalogStore extends AutoCloseable {
    /** 同一连接上的查询与变更操作。 */
    interface Sql {
        /**
         * 锁定当前租户的有效商品，供应商必须保持锁至操作结束。
         * @param tenant 可信租户
         * @param code 商品编码
         * @return 商品标识，不存在时为空
         */
        Mono<Long> lockProduct(String tenant, String code);

        /**
         * 查询一组原生列。
         * @param statement 参数化 SQL
         * @param args 按顺序绑定的参数
         * @return 结果行
         */
        Mono<List<Object[]>> query(String statement, Object... args);

        /**
         * 变更数据。
         * @param statement 参数化 SQL
         * @param args 按顺序绑定的参数
         * @return 影响行数
         */
        Mono<Integer> change(String statement, Object... args);
    }

    /**
     * 在事务中执行一次商品管理请求。
     * @param work 仅在事务内部执行的操作
     * @param <T> 业务结果类型
     * @return 提交后的业务结果
     */
    <T> Mono<T> execute(Function<Sql, Mono<T>> work);

    /**
     * JPA 和 Panache 的实体管理器是线程绑定的，禁止异步跨越本地事务。
     * @param sql 同一线程的查询执行器
     * @param work 商品事务
     * @param <T> 业务结果类型
     * @return 当前事务中的操作结果
     */
    static <T> T synchronous(Sql sql, Function<Sql, Mono<T>> work) {
        CompletableFuture<T> result = work.apply(sql).toFuture();
        if (!result.isDone()) {
            result.cancel(true);
            throw new IllegalStateException("同步事务不能切换线程");
        }
        return result.join();
    }

    @Override
    default void close() {
        // 容器管理的后端不在宿主中重复释放资源。
    }
}
