package io.ddd4j.javalin.auth.jwt;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.ddd4j.core.auth.AuthPrincipal;
import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.core.util.SubjectKit;
import io.ddd4j.javalin.auth.oidc.OidcAuthenticationException;
import io.ddd4j.javalin.auth.oidc.OidcSubjectProvider;
import io.ddd4j.javalin.auth.oidc.OidcSubjectScope;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Ddd4jJwtJavalinModuleTest {
    private final byte[] key = new SecureRandom().generateSeed(64);
    private final HmacJwtVerifier verifier = new HmacJwtVerifier(key, "issuer", "orders");

    @Test
    void providerIsSingletonAndRegisteredWithSubjectKit() {
        Injector injector = Guice.createInjector(new Ddd4jJwtJavalinModule(verifier));
        SubjectProvider provider = injector.getInstance(SubjectProvider.class);
        assertInstanceOf(OidcSubjectProvider.class, provider);
        assertSame(provider, injector.getInstance(SubjectProvider.class));
        assertSame(provider.getSubject(), SubjectKit.getSubject());
    }

    @Test
    void customVerifierBindsAndClearsPrincipal() {
        Ddd4jJwtJavalinModule module = new Ddd4jJwtJavalinModule(token ->
                new AuthPrincipal().setLoginId("verified"));
        Guice.createInjector(module);
        assertFalse(SubjectKit.getSubject().isAuthenticated());
        try (OidcSubjectScope ignored = module.provider().authenticate("test")) {
            assertEquals("verified", SubjectKit.getSubject().getLoginId());
        }
        assertFalse(SubjectKit.getSubject().isAuthenticated());
    }

    @Test
    void verifiesSignatureAndMapsPermissions() throws JOSEException {
        Ddd4jJwtJavalinModule module = new Ddd4jJwtJavalinModule(verifier);
        Guice.createInjector(module);
        try (OidcSubjectScope ignored = module.provider().authenticate(sign(claims(), key, JWSAlgorithm.HS256))) {
            assertTrue(SubjectKit.getSubject().isAuthenticated());
            assertTrue(SubjectKit.getSubject().isPermitted("orders:read"));
            assertFalse(SubjectKit.getSubject().isPermitted("orders:delete"));
        }
        assertFalse(SubjectKit.getSubject().isAuthenticated());
    }

    @Test
    void rejectsWrongAlgorithmKeyAndMalformedInput() {
        assertThrows(IllegalArgumentException.class, () -> new HmacJwtVerifier(new byte[8], "issuer", "orders"));
        assertThrows(OidcAuthenticationException.class, () -> verifier.verify("bad"));
        assertThrows(OidcAuthenticationException.class, () -> verifier.verify(sign(claims(), new byte[64], JWSAlgorithm.HS256)));
        assertThrows(OidcAuthenticationException.class, () -> verifier.verify(sign(claims(), key, JWSAlgorithm.HS512)));
    }

    @Test
    void rejectsUntrustedOrExpiredClaims() {
        Date future = Date.from(Instant.now().plusSeconds(3600));
        for (JWTClaimsSet.Builder invalid : List.of(claims().issuer("other"), claims().audience("other"),
                claims().expirationTime(null), claims().expirationTime(new Date(0)), claims().subject(" "),
                claims().issueTime(null), claims().issueTime(future), claims().notBeforeTime(future))) {
            assertThrows(OidcAuthenticationException.class,
                    () -> verifier.verify(sign(invalid, key, JWSAlgorithm.HS256)));
        }
    }

    private JWTClaimsSet.Builder claims() {
        return new JWTClaimsSet.Builder().issuer("issuer").audience("orders").subject("alice")
                .issueTime(new Date()).expirationTime(Date.from(Instant.now().plusSeconds(120)))
                .claim("permissions", List.of("orders:read"));
    }

    private String sign(JWTClaimsSet.Builder builder, byte[] secret, JWSAlgorithm algorithm) throws JOSEException {
        SignedJWT token = new SignedJWT(new JWSHeader.Builder(algorithm).type(JOSEObjectType.JWT).build(), builder.build());
        token.sign(new MACSigner(secret));
        return token.serialize();
    }
}
