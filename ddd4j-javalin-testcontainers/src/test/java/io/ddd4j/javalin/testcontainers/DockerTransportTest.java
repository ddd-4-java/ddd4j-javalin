package io.ddd4j.javalin.testcontainers;

import com.github.dockerjava.zerodep.ZerodepDockerHttpClient;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DockerTransportTest {

    @Test
    void shouldUseOnlyOneTransportAndUnshadedHttpComponents() throws IOException {
        ClassLoader loader = ZerodepDockerHttpClient.class.getClassLoader();
        String prefix = "com/github/dockerjava/zerodep/";
        assertEquals(1, Collections.list(loader.getResources(prefix + "ZerodepDockerHttpClient.class")).size());
        assertNull(loader.getResource("META-INF/maven/com.github.docker-java/docker-java-transport-zerodep/pom.properties"));
        for (String resource : new String[] {
                "org/apache/hc/client5/http/impl/classic/HttpClients.class",
                "org/apache/hc/core5/http/HttpRequest.class",
                "org/apache/hc/core5/http2/hpack/HPackDecoder.class"
        }) {
            assertEquals(1, Collections.list(loader.getResources(resource)).size(), resource);
            assertNull(loader.getResource(prefix + "shaded/" + resource), resource);
        }
    }
}
