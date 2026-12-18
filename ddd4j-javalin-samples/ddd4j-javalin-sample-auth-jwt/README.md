# Javalin 本地 JWT 示例

运行 JwtAuthApplication.main，在 127.0.0.1 的 8080 端口提供订单读取示例。无需启动 Spring、Redis 或身份服务器。先在同一个终端生成两个独立随机值。

```bash
export JWT_SECRET_BASE64="$(openssl rand -base64 32)"
export JWT_DEMO_LOGIN_KEY="$(openssl rand -hex 32)"
./mvnw -pl :ddd4j-javalin-sample-auth-jwt -am install
./mvnw -pl :ddd4j-javalin-sample-auth-jwt exec:java -Dexec.mainClass=io.ddd4j.javalin.sample.auth.jwt.JwtAuthApplication &
```

待服务启动后，在同一终端运行以下请求。需要 curl 和 jq。请求头从标准输入读取，不输出令牌。

```bash
base=http://127.0.0.1:8080/auth
token=$(printf 'X-Demo-Key: %s\n' "$JWT_DEMO_LOGIN_KEY" | curl -fsS -H @- -X POST "$base/login" | jq -er .token)
jwt_demo_get() {
    printf 'Authorization: Bearer %s\n' "$token" | curl -sS -H @- -w '\n%{http_code}\n' "$base/$1"
}
jwt_demo_get me
jwt_demo_get 'check/permission?permission=orders:read'
jwt_demo_get 'check/permission?permission=orders:delete'
jwt_demo_get 'check/role?role=reader'
unset token
jwt_demo_get me
```

预期依次得到 200、200、403、200、401。登录凭证只映射到固定的 demo-user，不能用请求参数选择身份。令牌有效期 5 分钟，客户端退出时清除令牌。即时撤销需要接入服务端撤销状态。严禁将演示签发接口直接暴露到公网。

## 接入自有签发方

业务应用可直接传入自定义验签器，复用 Guice、SubjectKit 与 Javalin 的身份绑定和清理。自定义实现必须先验证签名和可信声明，失败抛出 OidcAuthenticationException。不能仅解码载荷。远程 JWKS 场景可直接使用独立 auth-oidc 模块。

```java
Ddd4jJwtJavalinModule auth = new Ddd4jJwtJavalinModule(myVerifier::verify);
Guice.createInjector(auth);
auth.register(app, Set.of());
```

本地验签器固定 HS256 和 JWT 类型，要求有效的 iss、aud、sub、iat、exp，校验可选 nbf。签名密钥至少 32 字节，生产环境应由密钥管理服务提供。不要记录请求头、令牌或密钥。
