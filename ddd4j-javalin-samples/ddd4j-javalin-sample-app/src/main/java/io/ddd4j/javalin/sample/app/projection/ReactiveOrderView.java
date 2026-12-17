package io.ddd4j.javalin.sample.app.projection;

import io.ddd4j.core.cqrs.query.QueryHandler;
import io.ddd4j.javalin.sample.app.ReactiveCatalogService;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 按租户和订单号串行重建快照。前一笔读取结束前，下一笔不会向数据库发起查询。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
public final class ReactiveOrderView implements QueryHandler<ProjectedTradeOrderQuery, TradeOrderSnapshot> {
    /**
     * 装配交易用例的依赖。
     * @param service 共享交易服务
     */
    public ReactiveOrderView(ReactiveCatalogService service) {
        this.service = service;
    }

    private final ReactiveCatalogService service;
    private final ConcurrentHashMap<ProjectedTradeOrderQuery, TradeOrderSnapshot> views = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<ProjectedTradeOrderQuery, Sinks.One<Void>> pending = new ConcurrentHashMap<>();

    /**
     * 即使排队的请求被取消，后续请求也必须等前一笔读完。
     *
     * @param key 租户与订单号组成的投影键
     * @return 按订单串行重建的读模型
     */
    public Mono<TradeOrderSnapshot> rebuild(ProjectedTradeOrderQuery key) {
        return Mono.defer(() -> {
            Sinks.One<Void> done = Sinks.one();
            Sinks.One<Void> previous = pending.put(key, done);
            Mono<Void> turn = Objects.isNull(previous) ? Mono.empty() : previous.asMono();
            return turn.then(service.order(key.getTenantId(), key.getOrderNo())).map(TradeOrderSnapshot::from)
                    .doOnNext(value -> views.put(key, value))
                    .doFinally(signal -> {
                        pending.remove(key, done);
                        done.tryEmitEmpty();
                    }).cache();
        });
    }

    @Override
    public Class<ProjectedTradeOrderQuery> queryType() {
        return ProjectedTradeOrderQuery.class;
    }

    @Override
    public TradeOrderSnapshot handle(ProjectedTradeOrderQuery query) {
        return Optional.ofNullable(views.get(query)).orElseThrow(() -> new NoSuchElementException("订单尚未投影"));
    }
}
