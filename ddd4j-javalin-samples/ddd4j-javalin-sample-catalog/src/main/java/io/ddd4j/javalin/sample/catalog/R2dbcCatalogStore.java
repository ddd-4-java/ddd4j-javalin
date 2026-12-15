package io.ddd4j.javalin.sample.catalog;

import io.ddd4j.data.r2dbc.transaction.R2dbcTransactions;
import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactoryOptions;
import io.r2dbc.spi.Result;
import io.r2dbc.spi.Statement;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.function.Function;

/** 一次订阅对应一个连接，提交、错误回滚、取消回滚与归还由上游 R2dbcTransactions 管理。 */
final class R2dbcCatalogStore implements CatalogStore {
    private final R2dbcTransactions transactions;
    private final Semaphore capacity = new Semaphore(6);

    R2dbcCatalogStore(String jdbc, String user, String password) {
        String url = "r2dbc:" + jdbc.substring("jdbc:".length()).split("\\?", 2)[0];
        ConnectionFactoryOptions options = ConnectionFactoryOptions.parse(url).mutate()
                .option(ConnectionFactoryOptions.USER, user)
                .option(ConnectionFactoryOptions.PASSWORD, password)
                .option(ConnectionFactoryOptions.CONNECT_TIMEOUT, Duration.ofSeconds(3))
                .build();
        transactions = new R2dbcTransactions(ConnectionFactories.get(options));
    }

    @Override
    public <T> Mono<T> execute(Function<Sql, Mono<T>> work) {
        return Mono.defer(() -> {
            if (!capacity.tryAcquire()) {
                return Mono.error(new RejectedExecutionException("商品维护连接已满"));
            }
            return transactions.execute(connection -> work.apply(new ReactiveSql(connection)))
                    .timeout(Duration.ofSeconds(12)).doFinally(signal -> capacity.release());
        });
    }

    private static final class ReactiveSql implements Sql {
        private final Connection connection;

        private ReactiveSql(Connection connection) {
            this.connection = connection;
        }

        private Flux<? extends Result> run(String sql, Object[] args) {
            return Flux.defer(() -> {
                Statement statement = connection.createStatement(sql);
                for (int index = 0; index < args.length; index++) {
                    statement.bind(index, args[index]);
                }
                return Flux.from(statement.execute());
            });
        }

        @Override
        public Mono<Long> lockProduct(String tenant, String code) {
            return query("SELECT id FROM goods_spu WHERE tenant_id=? AND spu_code=? AND deleted=0 FOR UPDATE",
                    tenant, code).flatMap(rows -> rows.isEmpty() ? Mono.empty()
                    : Mono.just(((Number) rows.get(0)[0]).longValue()));
        }

        @Override
        public Mono<List<Object[]>> query(String sql, Object... args) {
            return run(sql, args).concatMap(result -> result.map((row, metadata) -> {
                Object[] values = new Object[metadata.getColumnMetadatas().size()];
                for (int index = 0; index < values.length; index++) {
                    values[index] = row.get(index);
                }
                return values;
            })).collectList();
        }

        @Override
        public Mono<Integer> change(String sql, Object... args) {
            return run(sql, args).concatMap(Result::getRowsUpdated)
                    .map(Number::intValue).reduce(0, Integer::sum);
        }
    }
}
