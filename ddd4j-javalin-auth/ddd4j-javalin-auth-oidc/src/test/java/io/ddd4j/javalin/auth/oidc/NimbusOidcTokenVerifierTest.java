package io.ddd4j.javalin.auth.oidc;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.ddd4j.core.auth.AuthPrincipal;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Date;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Nimbus OIDC 验签器单元测试。
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 7.1.x
 */
class NimbusOidcTokenVerifierTest {

    private RSAKey rsaKey;
    private HttpServer server;
    private final AtomicInteger keyRequests = new AtomicInteger();
    private volatile int unavailableRequests;
    private volatile int delayMillis;
    private volatile byte[] jwks;
    private String issuer;
    private NimbusOidcTokenVerifier verifier;

    @BeforeEach
    void setUp() throws Exception {
        rsaKey = new RSAKeyGenerator(2048).keyID("test-key").generate();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        jwks = new JWKSet(rsaKey.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
        server.createContext("/certs", this::serveKeys);
        server.start();
        issuer = "http://127.0.0.1:" + server.getAddress().getPort() + "/realms/test";
        verifier = new NimbusOidcTokenVerifier(OidcProperties.builder()
                .issuer(issuer)
                .jwksUri(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/certs"))
                .audiences(Set.of("ddd4j-api"))
                .build());
    }

    private void serveKeys(HttpExchange exchange) throws IOException {
        try {
            if (keyRequests.incrementAndGet() <= unavailableRequests) {
                exchange.sendResponseHeaders(503, -1);
                return;
            }
            if (delayMillis > 0) {
                // 模拟冷启动时首次生成公钥集的开销，延迟只注入本地测试服务。
                TimeUnit.MILLISECONDS.sleep(delayMillis);
            }
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, jwks.length);
            exchange.getResponseBody().write(jwks);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } finally {
            exchange.close();
        }
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void shouldVerifySignedTokenAndMapAllowlistedClaims() throws Exception {
        AuthPrincipal principal = verifier.verify(token(issuer, "ddd4j-api", Instant.now().plusSeconds(60)));

        assertEquals("user-42", principal.getLoginId());
        assertEquals("user-42", principal.getUserId());
        assertEquals("tenant-7", principal.getOrgId());
        assertEquals(Set.of("order:read"), principal.getPerms());
        assertEquals("admin", principal.getRoles().get(0).getRoleCode());
    }

    @Test
    void shouldRejectWrongIssuerAudienceAndExpiredToken() throws Exception {
        assertThrows(OidcAuthenticationException.class,
                () -> verifier.verify(token("https://evil.example", "ddd4j-api", Instant.now().plusSeconds(60))));
        assertThrows(OidcAuthenticationException.class,
                () -> verifier.verify(token(issuer, "another-api", Instant.now().plusSeconds(60))));
        assertThrows(OidcAuthenticationException.class,
                () -> verifier.verify(token(issuer, "ddd4j-api", Instant.now().minusSeconds(120))));
    }

    @Test
    void shouldRejectAlgorithmOutsideAllowlist() throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject("user-42")
                .audience("ddd4j-api")
                .expirationTime(Date.from(Instant.now().plusSeconds(60)))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(new MACSigner(new byte[32]));

        assertThrows(OidcAuthenticationException.class, () -> verifier.verify(jwt.serialize()));
    }

    @Test
    void shouldAcceptSlowColdStartAndCacheTheVerifiedKeys() throws Exception {
        delayMillis = 850;
        String signed = token(issuer, "ddd4j-api", Instant.now().plusSeconds(60));

        assertEquals("user-42", verifier.verify(signed).getLoginId());
        assertEquals("user-42", verifier.verify(signed).getLoginId());
        assertEquals(1, keyRequests.get());
    }

    @Test
    void shouldRetryTransientFailureOnceAndVerifyTheSignature() throws Exception {
        unavailableRequests = 1;
        String signed = token(issuer, "ddd4j-api", Instant.now().plusSeconds(60));

        assertEquals("user-42", verifier.verify(signed).getLoginId());
        assertEquals(2, keyRequests.get());
    }

    @Test
    void shouldReturnUnavailableOnConfiguredReadTimeout() throws Exception {
        delayMillis = 850;
        verifier = new NimbusOidcTokenVerifier(OidcProperties.builder()
                .issuer(issuer)
                .jwksUri(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/certs"))
                .audiences(Collections.singleton("ddd4j-api"))
                .jwksReadTimeoutMs(100)
                .build());
        String signed = token(issuer, "ddd4j-api", Instant.now().plusSeconds(60));

        assertThrows(OidcProviderUnavailableException.class, () -> verifier.verify(signed));
    }

    @Test
    void shouldRejectUnknownKeyAfterSuccessfulRefresh() throws Exception {
        rsaKey = new RSAKeyGenerator(2048).keyID("unknown").generate();
        String signed = token(issuer, "ddd4j-api", Instant.now().plusSeconds(60));

        assertThrows(OidcAuthenticationException.class, () -> verifier.verify(signed));
        assertEquals(2, keyRequests.get());
    }

    @Test
    void shouldRejectMalformedKeySetAsProviderFailure() throws Exception {
        jwks = "not-json".getBytes(StandardCharsets.UTF_8);
        String signed = token(issuer, "ddd4j-api", Instant.now().plusSeconds(60));

        assertThrows(OidcProviderUnavailableException.class, () -> verifier.verify(signed));
    }

    @Test
    void shouldDistinguishOutageFromBadSignatureAndRecoverOverHttp() throws Exception {
        unavailableRequests = 2;
        String signed = token(issuer, "ddd4j-api", Instant.now().plusSeconds(60));
        OidcSubjectProvider provider = new OidcSubjectProvider(verifier);
        Javalin app = Javalin.create();
        OidcHttpAuthentication.register(app, provider, Collections.emptySet());
        app.unsafe.routes.post("/production", context -> context.result(provider.getSubject().getLoginIdAsString()));
        app.start("127.0.0.1", 0);
        try {
            HttpResponse<String> unavailable = post(app, signed);
            assertEquals(503, unavailable.statusCode());
            assertEquals("{\"code\":\"OIDC_PROVIDER_UNAVAILABLE\",\"message\":\"Authentication failed\"}",
                    unavailable.body());
            assertEquals(2, keyRequests.get());

            HttpResponse<String> recovered = post(app, signed);
            assertEquals(200, recovered.statusCode());
            assertEquals("user-42", recovered.body());
            rsaKey = new RSAKeyGenerator(2048).keyID("test-key").generate();
            assertEquals(401, post(app, token(issuer, "ddd4j-api", Instant.now().plusSeconds(60))).statusCode());
            assertEquals(3, keyRequests.get());
        } finally {
            app.stop();
        }
    }

    private HttpResponse<String> post(Javalin app, String signed) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + app.port() + "/production"))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + signed)
                .POST(HttpRequest.BodyPublishers.noBody()).build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String token(String tokenIssuer, String audience, Instant expiresAt) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(tokenIssuer)
                .subject("user-42")
                .audience(audience)
                .expirationTime(Date.from(expiresAt))
                .notBeforeTime(Date.from(Instant.now().minusSeconds(5)))
                .claim("tenant_id", "tenant-7")
                .claim("permissions", Set.of("order:read"))
                .claim("roles", Set.of("admin"))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(rsaKey.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(rsaKey));
        return jwt.serialize();
    }
}
