package io.ddd4j.javalin.auth.oidc;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OidcPropertiesTest {

    @Test
    void shouldRequireHttpsForRemoteJwksEndpoint() {
        assertThrows(IllegalArgumentException.class, () -> OidcProperties.builder()
                .issuer("https://id.example.com/realms/main")
                .jwksUri(URI.create("http://id.example.com/realms/main/certs"))
                .audiences(Collections.singleton("ddd4j-api"))
                .build());
    }

    @Test
    void shouldAllowLoopbackHttpForContainerTests() {
        OidcProperties properties = OidcProperties.builder()
                .issuer("http://127.0.0.1:18080/realms/test")
                .jwksUri(URI.create("http://127.0.0.1:18080/realms/test/certs"))
                .audiences(Collections.singleton("ddd4j-api"))
                .clockSkew(Duration.ofSeconds(30))
                .build();

        assertEquals(Collections.singleton("RS256"), properties.getAllowedAlgorithms());
        assertEquals(Duration.ofSeconds(30), properties.getClockSkew());
        assertEquals(2_000, properties.getJwksConnectTimeoutMs());
        assertEquals(3_000, properties.getJwksReadTimeoutMs());
    }

    @Test
    void shouldRequireFinitePositiveJwksTimeouts() {
        OidcProperties.Builder builder = OidcProperties.builder()
                .issuer("https://id.example.com")
                .jwksUri(URI.create("https://id.example.com/certs"))
                .audiences(Collections.singleton("ddd4j-api"));
        assertThrows(IllegalArgumentException.class, () -> builder.jwksConnectTimeoutMs(0).build());
        assertThrows(IllegalArgumentException.class,
                () -> builder.jwksConnectTimeoutMs(100).jwksReadTimeoutMs(-1).build());
        OidcProperties configured = builder.jwksReadTimeoutMs(200).build();
        assertEquals(100, configured.getJwksConnectTimeoutMs());
        assertEquals(200, configured.getJwksReadTimeoutMs());
    }
}
