package io.ddd4j.javalin.auth.jwt;

import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.javalin.auth.AbstractAuthJavalinModule;
import io.ddd4j.javalin.auth.oidc.OidcHttpAuthentication;
import io.ddd4j.javalin.auth.oidc.OidcSubjectProvider;
import io.ddd4j.javalin.auth.oidc.OidcTokenVerifier;
import io.javalin.Javalin;

import java.util.Objects;
import java.util.Set;

/** 将本地 JWT 或业务验签器接入 Guice、SubjectKit 和请求生命周期。 */
public final class Ddd4jJwtJavalinModule extends AbstractAuthJavalinModule {
    private final OidcSubjectProvider provider;

    /**
     * 使用业务提供的 JWT 校验器创建认证模块。
     *
     * @param verifier 负责验签、声明校验和身份映射的业务实现
     */
    public Ddd4jJwtJavalinModule(OidcTokenVerifier verifier) {
        this.provider = new OidcSubjectProvider(Objects.requireNonNull(verifier, "verifier"));
    }

    /**
     * 为 HTTP 入口注册认证和请求结束清理。
     * @param app 当前 Javalin 实例
     * @param publicPaths 明确允许匿名访问的路径，空集代表全部保护
     */
    public void register(Javalin app, Set<String> publicPaths) {
        OidcHttpAuthentication.register(app, provider, publicPaths);
    }

    @Override
    protected SubjectProvider subjectProvider() {
        return provider;
    }

    OidcSubjectProvider provider() {
        return provider;
    }
}
