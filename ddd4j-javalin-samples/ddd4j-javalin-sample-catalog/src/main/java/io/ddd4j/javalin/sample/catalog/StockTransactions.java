package io.ddd4j.javalin.sample.catalog;

import io.ddd4j.core.context.ThreadContext;
import io.ddd4j.core.ddd.event.DomainEventPublisher;
import io.ddd4j.data.mybatis.config.Ddd4jMybatisConfigurer;
import io.ddd4j.data.mybatis.context.Ddd4jTenantContext;
import io.ddd4j.sample.order.adapter.http.CatalogApi;
import io.ddd4j.sample.order.app.CatalogService;
import io.ddd4j.sample.order.client.command.PlaceTradeOrderCmd;
import io.ddd4j.sample.order.domain.exception.DuplicateTradeKey;
import io.ddd4j.sample.order.domain.exception.TradeOrderStateConflict;
import io.ddd4j.sample.order.domain.gateway.TradeSession;
import io.ddd4j.sample.order.domain.model.GoodsSkuOffer;
import io.ddd4j.sample.order.domain.model.TradeOrder;
import io.ddd4j.sample.order.infrastructure.CatalogDatabase;
import io.ddd4j.sample.order.infrastructure.persistence.CatalogMapper;
import io.ddd4j.sample.order.infrastructure.persistence.MybatisRepositories;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.ResultMap;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.exceptions.PersistenceException;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.session.TransactionIsolationLevel;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.time.Clock;
import java.util.Objects;
import java.util.function.Function;

/** 仅替换下单事务。上游报价只允许不限量，限量时还须在发布事件前核验本次写入后的总占用。 */
final class StockTransactions implements TradeSession.Transactions {
    static final String USED = "SELECT COALESCE(SUM(i.quantity),0) FROM trade_order_item i "
            + "JOIN trade_order o ON o.tenant_id=i.tenant_id AND o.id=i.order_id "
            + "WHERE i.tenant_id=s.tenant_id AND i.sku_id=s.id AND i.deleted=0 AND o.deleted=0 "
            + "AND o.order_state<>'CANCELLED'";
    private final Ddd4jTenantContext tenants = new Ddd4jTenantContext();
    private final SqlSessionFactory sessions;

    private StockTransactions(DataSource source) {
        Configuration config = new Configuration(new Environment("catalog-stock", new JdbcTransactionFactory(), source));
        config.setMapUnderscoreToCamelCase(true);
        config.addInterceptor(new Ddd4jMybatisConfigurer().build());
        config.addMapper(CatalogMapper.class);
        config.addMapper(StockMapper.class);
        sessions = new SqlSessionFactoryBuilder().build(config);
    }

    static CatalogApi create(DataSource source, DomainEventPublisher publisher) {
        Clock clock = Clock.systemUTC();
        TradeSession.Transactions common = CatalogDatabase.open(source);
        CatalogService placement = new CatalogService(new StockTransactions(source), publisher, clock);
        return new CatalogApi(new CatalogService(common, publisher, clock) {
            @Override
            public TradeOrder place(PlaceTradeOrderCmd command) {
                return placement.place(command);
            }
        });
    }

    @Override
    public <T> T execute(String tenant, Function<TradeSession, T> work) {
        // 报价锁保持至提交。等待其他订单释放锁后要能读到最新已提交占用，重复明细按行累加。
        try (ThreadContext.Scope context = ThreadContext.open();
             Ddd4jTenantContext.Scope scope = tenants.open(tenant);
             SqlSession session = sessions.openSession(TransactionIsolationLevel.READ_COMMITTED)) {
            StockMapper mapper = session.getMapper(StockMapper.class);
            T result = work.apply(new MybatisRepositories(mapper, tenant));
            if (result instanceof TradeOrder && mapper.exceeded(tenant, ((TradeOrder) result).id()) > 0) {
                throw new TradeOrderStateConflict("可售库存不足");
            }
            session.commit();
            return result;
        } catch (PersistenceException failure) {
            for (Throwable cause = failure; Objects.nonNull(cause); cause = cause.getCause()) {
                if (cause instanceof SQLException) {
                    int code = ((SQLException) cause).getErrorCode();
                    if (code == 1062) {
                        throw new DuplicateTradeKey(failure);
                    }
                    if (code == 1213 || code == 1205) {
                        throw new TradeOrderStateConflict("库存正被修改，请稍后重试");
                    }
                }
            }
            throw failure;
        }
    }

    interface StockMapper extends CatalogMapper {
        @Override
        @ResultMap("io.ddd4j.sample.order.infrastructure.persistence.CatalogMapper.offer")
        @Select("SELECT s.id AS sku_id,g.spu_name,s.sku_name,s.sale_price_cent FROM goods_sku s "
                + "JOIN goods_spu g ON g.tenant_id=s.tenant_id AND g.id=s.spu_id "
                + "WHERE s.tenant_id=#{tenant} AND s.sku_code=#{skuCode} AND s.deleted=0 AND g.deleted=0 "
                + "AND g.is_on_sale=1 AND s.stock_mode IN ('LIMITED','UNLIMITED') AND s.sale_price_cent IS NOT NULL "
                + "AND JSON_CONTAINS(g.applicable_shop_ids,JSON_QUOTE(CAST(#{shopId} AS CHAR))) FOR UPDATE")
        GoodsSkuOffer offer(@Param("tenant") String tenant, @Param("shopId") long shopId,
                            @Param("skuCode") String skuCode);

        @Select("SELECT COUNT(*) FROM goods_sku s WHERE s.tenant_id=#{tenant} AND s.stock_mode='LIMITED' "
                + "AND s.id IN (SELECT sku_id FROM trade_order_item WHERE tenant_id=#{tenant} AND order_id=#{order}) "
                + "AND s.stock_limit < (" + USED + ")")
        int exceeded(@Param("tenant") String tenant, @Param("order") Long order);
    }
}
