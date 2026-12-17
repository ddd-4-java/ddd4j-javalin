package io.ddd4j.javalin.sample.adapter.http.endpoint;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import io.ddd4j.javalin.sample.adapter.http.response.Reply;
import io.ddd4j.kit.lang.StrKit;

/**
 * 同步商品交易及资源释放契约。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
public interface CatalogEndpoints extends CatalogOperations<Reply>, AutoCloseable {
    @Override
    void close();

    @Override
    default Reply confirmPayment(String idempotencyKey, String tenant, String orderNo, String body) {
        if (StrKit.isBlank(idempotencyKey)) {
            return new Reply(400, JsonNodeFactory.instance.objectNode().put("error", "Idempotency-Key 不能为空"));
        }
        return submitPayment(idempotencyKey, tenant, orderNo, body);
    }
}
