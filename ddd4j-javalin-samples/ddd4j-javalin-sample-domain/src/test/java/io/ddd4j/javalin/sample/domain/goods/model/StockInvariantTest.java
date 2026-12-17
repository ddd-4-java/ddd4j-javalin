package io.ddd4j.javalin.sample.domain.goods.model;

import io.ddd4j.javalin.sample.domain.goods.exception.GoodsStateConflict;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StockInvariantTest {
    @Test
    void repeatedSkuLinesShareTheRemainingQuota() {
        GoodsSkuOffer offer = new GoodsSkuOffer(2L, "茶", "杯", 800L, 5L);
        Map<Long, Long> requested = new HashMap<>();
        offer.reserve(requested, 2L, 2L);
        offer.reserve(requested, 1L, 2L);
        assertEquals(3L, requested.get(2L));
        assertThrows(GoodsStateConflict.class, () -> offer.reserve(requested, 1L, 2L));
        assertThrows(GoodsStateConflict.class, () -> offer.reserve(new HashMap<>(), Long.MAX_VALUE, 1L));
    }
}
