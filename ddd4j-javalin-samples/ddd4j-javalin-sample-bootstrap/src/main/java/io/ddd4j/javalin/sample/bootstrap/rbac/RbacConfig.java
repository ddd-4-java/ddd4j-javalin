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
package io.ddd4j.javalin.sample.bootstrap.rbac;

import io.ddd4j.javalin.sample.app.rbac.RbacService;
import io.ddd4j.javalin.sample.infrastructure.rbac.InMemoryPermissionRepository;
import io.ddd4j.javalin.sample.infrastructure.rbac.InMemoryRoleRepository;
import io.ddd4j.javalin.sample.infrastructure.rbac.InMemoryUserRepository;

/**
 * 样例授权数据工厂。每个宿主只使用当前应用自己的仓储和授权数据。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
public final class RbacConfig {

    private RbacConfig() {
    }

    /**
     * 创建互相隔离的用户、角色和权限仓储。
     *
     * @return 尚未初始化演示账号的授权服务
     */
    public static RbacService newService() {
        return new RbacService(new InMemoryUserRepository(), new InMemoryRoleRepository(),
                new InMemoryPermissionRepository());
    }
}
