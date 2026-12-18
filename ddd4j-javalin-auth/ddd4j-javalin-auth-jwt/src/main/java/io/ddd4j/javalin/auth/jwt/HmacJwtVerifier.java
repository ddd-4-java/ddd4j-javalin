package io.ddd4j.javalin.auth.jwt;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.ddd4j.core.auth.AuthPrincipal;
import io.ddd4j.javalin.auth.oidc.NimbusOidcTokenVerifier;
import io.ddd4j.javalin.auth.oidc.OidcAuthenticationException;
import io.ddd4j.javalin.auth.oidc.OidcTokenVerifier;
import io.ddd4j.kit.lang.StrKit;

import java.text.ParseException;
import java.time.Instant;
import java.util.Date;
import java.util.Objects;

/** 使用本地共享密钥验证 HS256 JWT，仅信任已验证的身份、角色和权限。 */
public final class HmacJwtVerifier implements OidcTokenVerifier {

    private final MACVerifier verifier;
    private final String issuer;
    private final String audience;

    /**
     * 创建固定签发方和受众的校验器。
     * @param secret 至少 32 字节的随机密钥
     * @param issuer 可信签发方
     * @param audience 当前服务标识
     */
    public HmacJwtVerifier(byte[] secret, String issuer, String audience) {
        if (Objects.isNull(secret) || secret.length < 32 || StrKit.isBlank(issuer) || StrKit.isBlank(audience)) {
            throw new IllegalArgumentException("JWT requires a 256-bit or stronger secret, issuer and audience");
        }
        try {
            this.verifier = new MACVerifier(secret.clone());
        } catch (JOSEException exception) {
            throw new IllegalArgumentException("Invalid JWT key", exception);
        }
        this.issuer = issuer;
        this.audience = audience;
    }

    @Override
    public AuthPrincipal verify(String token) {
        if (StrKit.isBlank(token) || token.length() > 8192) {
            throw invalid();
        }
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())
                    || !JOSEObjectType.JWT.equals(jwt.getHeader().getType()) || !jwt.verify(verifier)) {
                throw invalid();
            }
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            Instant now = Instant.now();
            Date issued = claims.getIssueTime();
            Date expires = claims.getExpirationTime();
            Date start = claims.getNotBeforeTime();
            if (!issuer.equals(claims.getIssuer()) || !claims.getAudience().contains(audience)
                    || Objects.isNull(issued) || issued.toInstant().isAfter(now)
                    || Objects.isNull(expires) || !expires.toInstant().isAfter(now)
                    || (Objects.nonNull(start) && start.toInstant().isAfter(now))) {
                throw invalid();
            }
            return NimbusOidcTokenVerifier.mapPrincipal(claims);
        } catch (ParseException | JOSEException | IllegalArgumentException exception) {
            throw invalid();
        }
    }

    private static OidcAuthenticationException invalid() {
        return new OidcAuthenticationException("Invalid bearer token");
    }
}
