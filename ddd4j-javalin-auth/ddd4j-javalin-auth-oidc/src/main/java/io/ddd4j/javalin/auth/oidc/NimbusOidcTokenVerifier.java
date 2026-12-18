package io.ddd4j.javalin.auth.oidc;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.KeySourceException;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.proc.BadJOSEException;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jose.util.DefaultResourceRetriever;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.proc.ConfigurableJWTProcessor;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import io.ddd4j.core.auth.AuthPrincipal;
import io.ddd4j.kit.lang.StrKit;
import lombok.extern.slf4j.Slf4j;

import java.text.ParseException;
import java.time.Instant;
import java.util.Collection;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 基于 Nimbus JOSE + JWT 的 OIDC resource-server 验签器。
 */
@Slf4j
public final class NimbusOidcTokenVerifier implements OidcTokenVerifier {

    private final OidcProperties properties;
    private final ConfigurableJWTProcessor<SecurityContext> processor;

    /**
     * 构造 NimbusOidcTokenVerifier 实例并初始化依赖。
     * @param properties 配置属性。
     */
    public NimbusOidcTokenVerifier(OidcProperties properties) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        try {
            DefaultResourceRetriever retriever = new DefaultResourceRetriever(properties.getJwksConnectTimeoutMs(),
                    properties.getJwksReadTimeoutMs(), JWKSourceBuilder.DEFAULT_HTTP_SIZE_LIMIT);
            JWKSource<SecurityContext> source = JWKSourceBuilder.<SecurityContext>create(
                    properties.getJwksUri().toURL(), retriever).retrying(true).build();
            DefaultJWTProcessor<SecurityContext> jwtProcessor = new DefaultJWTProcessor<>();
            Set<JWSAlgorithm> algorithms = new HashSet<>();
            for (String algorithm : properties.getAllowedAlgorithms()) {
                algorithms.add(JWSAlgorithm.parse(algorithm));
            }
            jwtProcessor.setJWSKeySelector(new JWSVerificationKeySelector<>(algorithms, source));
            this.processor = jwtProcessor;
        } catch (Exception exception) {
            throw new IllegalArgumentException("jwksUri is invalid", exception);
        }
    }

    /**
     * 验证 OIDC 令牌并返回认证主体。
     * @param token 访问令牌。
     * @return 验证通过的认证主体。
     * @throws OidcAuthenticationException 令牌无效时抛出。
     * @throws OidcProviderUnavailableException OIDC 提供方不可用时抛出。
     */
    @Override
    public AuthPrincipal verify(String token) {
        if (StrKit.isBlank(token)) {
            throw new OidcAuthenticationException("Bearer token is required");
        }
        try {
            JWTClaimsSet claims = processor.process(token, null);
            validateClaims(claims);
            return mapPrincipal(claims);
        } catch (KeySourceException exception) {
            // JWKSourceBuilder 的取钥、解析和刷新异常均属于 KeySourceException。
            log.debug("OIDC key source unavailable: {}", exception.getClass().getSimpleName());
            throw new OidcProviderUnavailableException("OIDC provider is unavailable", exception);
        } catch (ParseException | BadJOSEException | JOSEException exception) {
            throw new OidcAuthenticationException("Bearer token is invalid", exception);
        }
    }

    private void validateClaims(JWTClaimsSet claims) throws ParseException {
        if (!properties.getIssuer().equals(claims.getIssuer())) {
            throw new OidcAuthenticationException("Bearer token is invalid");
        }
        List<String> audience = claims.getAudience();
        if (Objects.isNull(audience) || audience.stream().noneMatch(properties.getAudiences()::contains)) {
            throw new OidcAuthenticationException("Bearer token is invalid");
        }
        Instant now = Instant.now();
        Instant skewedPast = now.minus(properties.getClockSkew());
        Instant skewedFuture = now.plus(properties.getClockSkew());
        Date expiresAt = claims.getExpirationTime();
        Date notBefore = claims.getNotBeforeTime();
        if (Objects.isNull(expiresAt) || expiresAt.toInstant().isBefore(skewedPast)
                || Objects.nonNull(notBefore) && notBefore.toInstant().isAfter(skewedFuture)) {
            throw new OidcAuthenticationException("Bearer token is invalid");
        }
    }

    /**
     * 将已通过签名与声明校验的令牌映射为统一主体。
     * @param claims 已验证的声明
     * @return 请求主体
     * @throws ParseException 声明格式非法
     */
    public static AuthPrincipal mapPrincipal(JWTClaimsSet claims) throws ParseException {
        String subject = claims.getSubject();
        if (StrKit.isBlank(subject)) {
            throw new OidcAuthenticationException("Bearer token is invalid");
        }
        AuthPrincipal principal = new AuthPrincipal()
                .setLoginId(subject)
                .setUserId(subject)
                .setOrgId(claims.getClaim("tenant_id"))
                .setPerms(stringSet(claims.getClaim("permissions")))
                .setRoles(rolePairs(claims.getClaim("roles")));
        principal.setProfile(Map.of("issuer", claims.getIssuer(), "subject", subject));
        return principal;
    }

    private static Set<String> stringSet(Object value) {
        Set<String> result = new HashSet<>();
        if (value instanceof Collection<?>) {
            for (Object item : (Collection<?>) value) {
                if (item instanceof String && !StrKit.isBlank((String) item)) {
                    result.add((String) item);
                }
            }
        }
        return result;
    }

    private static List<AuthPrincipal.RolePair> rolePairs(Object value) {
        List<AuthPrincipal.RolePair> roles = new ArrayList<>();
        for (String role : stringSet(value)) {
            roles.add(new AuthPrincipal.RolePair().setRoleId(role).setRoleCode(role).setRoleName(role));
        }
        return roles;
    }
}
