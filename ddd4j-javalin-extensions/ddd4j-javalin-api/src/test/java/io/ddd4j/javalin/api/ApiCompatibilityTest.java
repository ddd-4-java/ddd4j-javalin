package io.ddd4j.javalin.api;

import com.baomidou.mybatisplus.extension.service.IService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.ddd4j.javalin.api.service.BaseServiceImpl;
import io.ddd4j.javalin.api.service.IBaseService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 校验旧版服务类型和接口响应的调用契约。 */
class ApiCompatibilityTest {

    @Test
    void preservesMybatisPlusServiceHierarchy() {
        assertTrue(IService.class.isAssignableFrom(IBaseService.class));
        assertTrue(ServiceImpl.class.isAssignableFrom(BaseServiceImpl.class));
        assertTrue(IBaseService.class.isAssignableFrom(BaseServiceImpl.class));
    }

    @Test
    void retainsPayloadInSuccessfulResponse() {
        ApiRestResponse<Integer> response = ApiRestResponse.success(42);
        assertTrue(response.isSuccess());
        assertEquals(ApiCode.SC_SUCCESS.getCode(), response.getCode());
        assertEquals(42, response.toMap().get("data"));
    }

    @Test
    void distinguishesBusinessFailureFromServerError() {
        ApiRestResponse<Void> failure = ApiRestResponse.fail("库存不足");
        ApiRestResponse<Void> error = ApiRestResponse.error("服务不可用");
        assertFalse(failure.isSuccess());
        assertFalse(error.isSuccess());
        assertEquals(ApiCode.SC_FAIL.getCode(), failure.getCode());
        assertEquals(ApiCode.SC_INTERNAL_SERVER_ERROR.getCode(), error.getCode());
        assertEquals("库存不足", failure.getMessage());
        assertEquals("服务不可用", error.getMessage());
    }
}
