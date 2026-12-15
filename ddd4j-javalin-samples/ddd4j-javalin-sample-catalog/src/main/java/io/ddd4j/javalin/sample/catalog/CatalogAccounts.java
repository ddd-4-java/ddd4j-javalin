package io.ddd4j.javalin.sample.catalog;

import io.ddd4j.core.auth.AuthPrincipal;
import io.ddd4j.core.subject.SubjectDataProvider;
import org.apache.shiro.realm.SimpleAccountRealm;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 两个演示账号的服务端授权表。客户端不能在登录时指定租户、角色或写权限。 */
final class CatalogAccounts implements SubjectDataProvider {
    static final String READ = "catalog:read";
    static final String WRITE = "catalog:write";
    private static final Map<String, String> TENANTS = Map.of("writer", "north", "reader", "south");
    private final Map<String, String> passwords;

    CatalogAccounts(String writer, String reader) {
        if (writer.equals(reader)) {
            throw new IllegalArgumentException("两个演示账号必须使用不同口令");
        }
        passwords = Map.of("writer", writer, "reader", reader);
    }

    AuthPrincipal authenticate(String username, String password) {
        String expected = passwords.get(username);
        if (Objects.isNull(expected) || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                password.getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        AuthPrincipal principal = new AuthPrincipal().setLoginId(username).setUserId(username).setAppId("catalog");
        principal.getProfile().put("tenant_id", TENANTS.get(username));
        return principal;
    }

    @Override
    public List<String> getRoleList(AuthPrincipal principal) {
        String user = Objects.toString(principal.getUserId(), "");
        return TENANTS.containsKey(user) ? List.of(user) : List.of();
    }

    @Override
    public List<String> getPermissionList(AuthPrincipal principal) {
        return permissions(Objects.toString(principal.getUserId(), ""));
    }

    private List<String> permissions(String user) {
        if ("writer".equals(user)) {
            return List.of(READ, WRITE);
        }
        return "reader".equals(user) ? List.of(READ) : List.of();
    }

    SimpleAccountRealm shiroRealm() {
        return new CatalogRealm();
    }

    private final class CatalogRealm extends SimpleAccountRealm {
        private CatalogRealm() {
            super("catalog");
            passwords.forEach((name, password) -> {
                addAccount(name, password, name);
                getUser(name).addStringPermissions(permissions(name));
            });
        }
    }
}
