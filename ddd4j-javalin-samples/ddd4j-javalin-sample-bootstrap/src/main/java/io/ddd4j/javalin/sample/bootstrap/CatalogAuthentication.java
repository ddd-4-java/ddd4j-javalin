package io.ddd4j.javalin.sample.bootstrap;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.ddd4j.core.auth.AuthPrincipal;
import io.ddd4j.core.auth.AuthRequest;
import io.ddd4j.core.subject.Subject;
import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.kit.lang.StrKit;
import io.javalin.config.JavalinConfig;
import io.javalin.http.Context;
import io.javalin.http.Handler;
import org.apache.shiro.mgt.DefaultSecurityManager;
import org.apache.shiro.session.InvalidSessionException;
import org.apache.shiro.subject.support.SubjectThreadState;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

/** 两种引擎共用 DDD4J 主体接口。每次请求都重新解析身份，禁止把主体或租户缓存到路由单例。 */
final class CatalogAuthentication {
    private static final String TOKEN = "catalog-token";
    private static final String PREFIX = "Bearer ";
    private static final ObjectMapper JSON = new ObjectMapper();
    private final CatalogAccounts accounts;
    private final SubjectProvider provider;
    private final DefaultSecurityManager shiro;

    CatalogAuthentication(CatalogAccounts accounts, SubjectProvider provider, boolean useShiro) {
        this.accounts = accounts;
        this.provider = provider;
        shiro = useShiro ? new DefaultSecurityManager(accounts.shiroRealm()) : null;
    }

    void register(JavalinConfig config) {
        if (Objects.nonNull(shiro)) {
            config.events.serverStopped(shiro::destroy);
            config.events.serverStartFailed(shiro::destroy);
        }
        config.router.mount(http -> {
            http.post("/auth/login", ctx -> withSubject(ctx, null, this::login));
            http.get("/auth/me", protectedRoute(CatalogAccounts.READ, (tenant, ctx) -> {
                AuthPrincipal principal = provider.getSubject().getPrincipal();
                ctx.json(Map.of("userId", principal.getUserId(), "tenantId", tenant));
            }));
            http.post("/auth/logout", protectedRoute(CatalogAccounts.READ, (tenant, ctx) -> {
                provider.getSubject().logout();
                ctx.status(204);
            }));
        });
    }

    private void login(Context ctx, Subject subject) {
        JsonNode request;
        try {
            request = JSON.readTree(ctx.body());
        } catch (JsonProcessingException malformed) {
            ctx.status(400).json(Map.of("error", "登录请求不是有效 JSON"));
            return;
        }
        String username = request.path("username").asText("");
        String password = request.path("password").asText("");
        AuthPrincipal principal = accounts.authenticate(username, password);
        if (Objects.isNull(principal)) {
            unauthorized(ctx);
            return;
        }
        AuthRequest login = AuthRequest.of(username).setPrincipal(principal).setTimeout(1800);
        if (Objects.nonNull(shiro)) {
            login.extra("credential", password);
        }
        String token = subject.login(login);
        ctx.header("Cache-Control", "no-store").json(Map.of("token", token));
    }

    Handler protectedRoute(String permission, BiConsumer<String, Context> action) {
        return ctx -> {
            List<String> tokens = Collections.list(ctx.req().getHeaders(TOKEN));
            if (tokens.size() != 1 || !tokens.get(0).startsWith(PREFIX)) {
                unauthorized(ctx);
                return;
            }
            String token = tokens.get(0).substring(PREFIX.length());
            if (StrKit.isBlank(token)) {
                unauthorized(ctx);
                return;
            }
            withSubject(ctx, token, (context, subject) -> {
                AuthPrincipal principal = subject.getPrincipal();
                if (Objects.isNull(principal)) {
                    unauthorized(context);
                    return;
                }
                String tenant = Objects.toString(principal.getProfile().get("tenant_id"), "");
                List<String> headers = Collections.list(context.req().getHeaders("X-Tenant-Id"));
                if (StrKit.isBlank(tenant) || (!headers.isEmpty() && !headers.equals(List.of(tenant)))
                        || !subject.isPermitted(permission)) {
                    context.status(403).json(Map.of("error", "无权访问当前资源"));
                    return;
                }
                action.accept(tenant, context);
            });
        };
    }

    private void withSubject(Context ctx, String token, BiConsumer<Context, Subject> action) {
        if (Objects.isNull(shiro)) {
            // Sa-Token 的 Servlet 过滤器由 Ddd4jSaTokenJavalinModule 安装并在 finally 中清理。
            action.accept(ctx, provider.getSubject());
            return;
        }
        org.apache.shiro.subject.Subject.Builder builder = new org.apache.shiro.subject.Subject.Builder(shiro);
        if (Objects.nonNull(token)) {
            builder.sessionId(token);
        }
        SubjectThreadState state;
        try {
            state = new SubjectThreadState(builder.buildSubject());
        } catch (InvalidSessionException invalid) {
            unauthorized(ctx);
            return;
        }
        state.bind();
        try {
            action.accept(ctx, provider.getSubject());
        } finally {
            state.restore();
        }
    }

    private static void unauthorized(Context ctx) {
        ctx.status(401).json(Map.of("error", "需要有效的登录凭证"));
    }
}
