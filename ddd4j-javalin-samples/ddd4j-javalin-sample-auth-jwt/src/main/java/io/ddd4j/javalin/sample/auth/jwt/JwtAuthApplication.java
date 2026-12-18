package io.ddd4j.javalin.sample.auth.jwt;

import com.google.inject.Guice;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.ddd4j.core.subject.Subject;
import io.ddd4j.core.util.SubjectKit;
import io.ddd4j.javalin.auth.jwt.Ddd4jJwtJavalinModule;
import io.ddd4j.javalin.auth.jwt.HmacJwtVerifier;
import io.javalin.Javalin;
import io.javalin.http.Context;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** 独立运行的本地 JWT 示例。演示凭证仅用于回环地址，生产系统应接入自己的身份服务。 */
public final class JwtAuthApplication {
    private static final String ISSUER = "ddd4j-local";
    private static final String AUDIENCE = "orders";
    private final MACSigner signer;
    private final byte[] loginKey;

    private JwtAuthApplication(byte[] secret, String credential) throws JOSEException {
        if (Objects.isNull(credential) || credential.isBlank() || credential.length() < 32
                || credential.equals(Base64.getEncoder().encodeToString(secret))) {
            throw new IllegalArgumentException("Provide an independent JWT_DEMO_LOGIN_KEY of at least 32 characters");
        }
        loginKey = credential.getBytes(StandardCharsets.UTF_8);
        signer = new MACSigner(secret);
    }

    /**
     * 使用环境变量中的独立随机密钥启动。
     * @param args 不接受命令行密钥
     * @throws JOSEException 签名器配置错误
     */
    public static void main(String[] args) throws JOSEException {
        String key = Objects.requireNonNull(System.getenv("JWT_SECRET_BASE64"), "JWT_SECRET_BASE64 is required");
        create(Base64.getDecoder().decode(key), System.getenv("JWT_DEMO_LOGIN_KEY")).start("127.0.0.1", 8080);
    }

    static Javalin create(byte[] secret, String credential) throws JOSEException {
        JwtAuthApplication demo = new JwtAuthApplication(secret, credential);
        Ddd4jJwtJavalinModule auth = new Ddd4jJwtJavalinModule(new HmacJwtVerifier(secret, ISSUER, AUDIENCE));
        Guice.createInjector(auth);
        Javalin app = Javalin.create();
        auth.register(app, Set.of("/auth/login"));
        app.unsafe.routes.get("/auth/me", ctx -> ctx.json(Map.of("userId", SubjectKit.getSubject().getPrincipal().getUserId())));
        app.unsafe.routes.post("/auth/login", demo::login);
        app.unsafe.routes.get("/auth/status", ctx -> ctx.json(Map.of("authenticated", SubjectKit.getSubject().isAuthenticated())));
        app.unsafe.routes.get("/auth/check/permission", ctx -> {
            Subject subject = SubjectKit.getSubject();
            String permission = ctx.queryParam("permission");
            boolean allowed = Objects.nonNull(permission) && subject.isPermitted(permission);
            ctx.status(allowed ? 200 : 403).json(Map.of("allowed", allowed));
        });
        app.unsafe.routes.get("/auth/check/role", ctx -> {
            String role = ctx.queryParam("role");
            boolean allowed = Objects.nonNull(role) && SubjectKit.getSubject().hasRole(role);
            ctx.status(allowed ? 200 : 403).json(Map.of("allowed", allowed));
        });
        return app;
    }

    private void login(Context ctx) throws JOSEException {
        String supplied = ctx.header("X-Demo-Key");
        if (Objects.isNull(supplied) || !MessageDigest.isEqual(loginKey, supplied.getBytes(StandardCharsets.UTF_8))) {
            ctx.status(401).result("Unauthorized");
            return;
        }
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder().issuer(ISSUER).audience(AUDIENCE)
                .subject("demo-user").jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(300)))
                .claim("roles", List.of("reader")).claim("permissions", List.of("orders:read")).build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.HS256).type(JOSEObjectType.JWT).build(), claims);
        jwt.sign(signer);
        ctx.header("Cache-Control", "no-store").json(Map.of("token", jwt.serialize(), "expiresIn", 300));
    }
}
