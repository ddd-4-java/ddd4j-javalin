package io.ddd4j.javalin.sample.auth.jwt;

import com.nimbusds.jose.util.JSONObjectUtils;
import io.javalin.Javalin;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtAuthApplicationTest {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    @Test
    void shouldEnforceBearerAndPermissionsOverHttp() throws Exception {
        String credential = UUID.randomUUID().toString();
        Javalin app = JwtAuthApplication.create(new SecureRandom().generateSeed(32), credential);
        try {
            app.start("127.0.0.1", 0);
            URI base = URI.create("http://127.0.0.1:" + app.port() + "/auth/");
            assertEquals(401, request(base.resolve("login"), "wrong", null).statusCode());
            HttpResponse<String> login = request(base.resolve("login?userId=admin"), credential, null);
            assertEquals(200, login.statusCode());
            String token = (String) JSONObjectUtils.parse(login.body()).get("token");
            assertEquals(401, request(base.resolve("me"), null, "invalid").statusCode());
            HttpResponse<String> me = request(base.resolve("me"), null, token);
            assertEquals(200, me.statusCode());
            assertEquals("demo-user", JSONObjectUtils.parse(me.body()).get("userId"));
            assertEquals(200, request(base.resolve("check/permission?permission=orders:read"), null, token).statusCode());
            assertEquals(403, request(base.resolve("check/permission?permission=orders:delete"), null, token).statusCode());
            assertEquals(200, request(base.resolve("check/role?role=reader"), null, token).statusCode());
            assertEquals(403, request(base.resolve("check/role?role=admin"), null, token).statusCode());
            assertEquals(403, request(base.resolve("check/role"), null, token).statusCode());
            assertTrue(request(base.resolve("status"), null, token).body().contains("true"));
            assertEquals(401, request(base.resolve("me"), null, null).statusCode());
        } finally {
            app.stop();
        }
    }

    private HttpResponse<String> request(URI uri, String credential, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10));
        if (Objects.nonNull(credential)) {
            builder.header("X-Demo-Key", credential).POST(HttpRequest.BodyPublishers.noBody());
        }
        if (Objects.nonNull(token)) {
            builder.header("Authorization", "Bearer " + token);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
