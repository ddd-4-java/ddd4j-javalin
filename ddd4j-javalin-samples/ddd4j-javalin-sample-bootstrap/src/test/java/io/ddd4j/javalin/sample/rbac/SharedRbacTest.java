/*
 * Copyright (c) 2024-2026 ddd4j project. All rights reserved.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.ddd4j.javalin.sample.rbac;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.ddd4j.core.ddd.repository.RepositoryRegistry;
import io.ddd4j.javalin.sample.app.goods.GoodsApplicationService;
import io.ddd4j.javalin.sample.app.rbac.RbacService;
import io.ddd4j.javalin.sample.app.rbac.TradeAction;
import io.ddd4j.javalin.sample.bootstrap.rbac.RbacConfig;
import io.ddd4j.javalin.sample.domain.goods.model.GoodsSpu;
import io.ddd4j.javalin.sample.domain.goods.query.GoodsSpuQuery;
import io.ddd4j.javalin.sample.domain.rbac.model.User;
import io.ddd4j.javalin.sample.infrastructure.goods.InMemoryGoodsSpuRepository;
import io.ddd4j.javalin.sample.infrastructure.rbac.InMemoryPermissionRepository;
import io.ddd4j.javalin.sample.infrastructure.rbac.InMemoryRoleRepository;
import io.ddd4j.javalin.sample.infrastructure.rbac.InMemoryUserRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 同时验证角色 ID、编码、用户直接授权和宿主数据隔离。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
class SharedRbacTest {

    @Test
    void idsNeverGrantTheRightsOfAMatchingRoleCode() {
        RbacService service = new RbacService(new InMemoryUserRepository(), new InMemoryRoleRepository(),
                new InMemoryPermissionRepository());
        service.createPermission("p1", "goods:view", "查看", "goods");
        service.createRole("admin", "reader", "读者", "");
        service.assignPermissionsToRole("admin", Set.of("p1"));
        service.createRole("manager", "admin", "管理员", "");
        service.grantPermission("admin", "goods:view");
        service.createPermission("p2", "goods:write", "修改", "goods");
        service.grantPermission("admin", "goods:write");
        service.createUser("u1", "alice", "secret", "读者");
        service.assignRolesToUser("u1", Set.of("admin"));
        assertEquals(Set.of("reader"), service.listRoleCodesOfUser("u1"));
        assertEquals(Set.of("goods:view"), service.listPermissionCodesOfUser("u1"));
        service.createUser("bob", "secret", "管理员", Set.of("admin"), Set.of("user:list"));
        assertEquals(Set.of("goods:view", "goods:write", "user:list"), service.listPermissionCodesOfUser("bob"));
        service.revokeRole("bob", "admin");
        assertEquals(Set.of("user:list"), service.listPermissionCodesOfUser("bob"));
        service.updateUser("u1", null, null, User.Status.DISABLED);
        assertNull(service.login("alice", "secret"));
        RbacService other = new RbacService(new InMemoryUserRepository(), new InMemoryRoleRepository(),
                new InMemoryPermissionRepository());
        assertTrue(other.listUsers().isEmpty());
    }

    private static RbacService permissionFixture(boolean writerRole) {
        RbacService service = RbacConfig.newService();
        Set<String> read = Set.of("order:read", TradeAction.GOODS_QUERY.getCode(), TradeAction.ORDER_QUERY.getCode());
        // 明确列出可写操作，取消订单和未来新增的权限不会自动授予写入者。
        Set<String> permissions = new LinkedHashSet<>(read);
        permissions.addAll(List.of("order:write", TradeAction.ORDER_CREATE.getCode(), TradeAction.ORDER_PAY.getCode(),
                TradeAction.ORDER_FULFILL.getCode(), TradeAction.GOODS_CREATE.getCode(), TradeAction.GOODS_UPDATE.getCode(),
                TradeAction.GOODS_DELETE.getCode(), TradeAction.GOODS_SALE.getCode(), TradeAction.SKU_PRICE.getCode()));
        permissions.forEach(code -> service.createPermission(code, code));
        service.createRole("reader", "只读用户", read);
        service.createUser("alice", "demo-password", "只读用户", Set.of("reader"), Set.of());
        if (writerRole) {
            service.createRole("writer", "写入者", permissions);
        }
        service.createUser("writer", "demo-password", "写入者",
                writerRole ? Set.of("writer") : Set.of(), writerRole ? Set.of() : permissions);
        return service;
    }

    @Test
    void roleAndDirectGrantsKeepTheSamePermissionsWithoutInventingARole() {
        RbacService tokens = permissionFixture(false);
        RbacService sessions = permissionFixture(true);
        Set<String> read = Set.of("order:read", "goods:spu:query", "trade:order:query");
        Set<String> write = Set.of("order:read", "order:write", "goods:spu:query", "trade:order:query",
                "trade:order:create", "trade:order:pay", "trade:order:fulfill", "goods:spu:create",
                "goods:spu:update", "goods:spu:delete", "goods:spu:sale", "goods:sku:price");
        for (RbacService service : new RbacService[]{tokens, sessions}) {
            assertEquals(Set.of("reader"), service.listRoleCodesOfUser("alice"));
            assertEquals(read, service.listPermissionCodesOfUser("alice"));
            assertEquals(write, service.listPermissionCodesOfUser("writer"));
            assertTrue(service.listPermissionCodesOfUser("unknown").isEmpty());
        }
        assertTrue(tokens.listRoleCodesOfUser("writer").isEmpty());
        assertEquals(Set.of("writer"), sessions.listRoleCodesOfUser("writer"));
        sessions.revokeRole("writer", "writer");
        assertTrue(sessions.listPermissionCodesOfUser("writer").isEmpty());
        assertEquals(write, tokens.listPermissionCodesOfUser("writer"));
    }

    @Test
    void credentialsAreAcceptedButNeverReturnedToTheHttpClient() throws Exception {
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        User account = mapper.readValue("{\"id\":\"demo\",\"username\":\"reader\",\"password\":\"secret\"}", User.class);
        assertEquals("secret", account.credential());
        assertFalse(mapper.valueToTree(account).has("password"));
    }

    @Test
    void goodsQueryRestoresTheCallingRepositoryEvenOnFailure() {
        InMemoryGoodsSpuRepository outer = new InMemoryGoodsSpuRepository();
        InMemoryGoodsSpuRepository inner = new InMemoryGoodsSpuRepository();
        GoodsApplicationService service = new GoodsApplicationService(inner);
        service.create("SKU", "套餐", BigDecimal.TEN, 1);
        RepositoryRegistry.withRepository(GoodsSpu.class, outer, () -> {
            assertEquals(1L, service.countQuery(new GoodsSpuQuery()));
            assertSame(outer, new GoodsSpuQuery().repository());
            GoodsSpuQuery failing = new GoodsSpuQuery() {
                private static final long serialVersionUID = 1L;

                @Override
                public long count() {
                    assertSame(inner, repository());
                    throw new IllegalStateException("查询中断");
                }
            };
            assertThrows(IllegalStateException.class, () -> service.countQuery(failing));
            assertSame(outer, new GoodsSpuQuery().repository());
            return null;
        });
    }
}
