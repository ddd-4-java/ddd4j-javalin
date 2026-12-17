package io.ddd4j.javalin.sample.bootstrap;

import io.ddd4j.core.auth.AuthPrincipal;
import io.ddd4j.core.subject.SubjectDataProvider;
import io.ddd4j.javalin.sample.app.rbac.RbacService;
import io.ddd4j.javalin.sample.app.rbac.TradeMember;
import io.ddd4j.javalin.sample.app.rbac.TradeMembership;
import io.ddd4j.javalin.sample.bootstrap.rbac.RbacConfig;
import io.ddd4j.javalin.sample.domain.rbac.model.User;
import org.apache.shiro.realm.SimpleAccountRealm;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** 两个演示账号的服务端授权表。客户端不能在登录时指定租户、角色或写权限。 */
final class CatalogAccounts implements SubjectDataProvider {
    static final String READ = "catalog:read";
    static final String WRITE = "catalog:write";
    private final RbacService rbac = RbacConfig.newService();
    private final TradeMembership membership = new TradeMembership(rbac, Map.of(
            "writer", new TradeMember("writer", 1001L, "north"),
            "reader", new TradeMember("reader", 1002L, "south")));

    CatalogAccounts(String writer, String reader) {
        if (writer.equals(reader)) {
            throw new IllegalArgumentException("两个演示账号必须使用不同口令");
        }
        rbac.createPermission(READ, "商品查询");
        rbac.createPermission(WRITE, "交易写入");
        rbac.createRole("writer", "商品管理员", Set.of(READ, WRITE));
        rbac.createRole("reader", "只读用户", Set.of(READ));
        rbac.createUser("writer", writer, "商品管理员", Set.of("writer"), Set.of());
        rbac.createUser("reader", reader, "只读用户", Set.of("reader"), Set.of());
    }

    AuthPrincipal authenticate(String username, String password) {
        User account = rbac.getUser(username);
        if (Objects.isNull(account) || account.isDisabled() || Objects.isNull(password)
                || !MessageDigest.isEqual(account.credential().getBytes(StandardCharsets.UTF_8),
                password.getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        AuthPrincipal principal = new AuthPrincipal().setLoginId(username).setUserId(username).setAppId("catalog");
        principal.getProfile().put("tenant_id", membership.require(username).getTenantId());
        return principal;
    }

    @Override
    public List<String> getRoleList(AuthPrincipal principal) {
        return rbac.getRoleList(principal);
    }

    @Override
    public List<String> getPermissionList(AuthPrincipal principal) {
        return rbac.getPermissionList(principal);
    }

    SimpleAccountRealm shiroRealm() {
        return new CatalogRealm();
    }

    private final class CatalogRealm extends SimpleAccountRealm {
        private CatalogRealm() {
            super("catalog");
            for (String name : List.of("writer", "reader")) {
                addAccount(name, rbac.findUser(name).credential(), name);
                getUser(name).addStringPermissions(rbac.listPermissionCodesOfUser(name));
            }
        }
    }
}
