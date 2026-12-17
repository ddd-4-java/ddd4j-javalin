package io.ddd4j.javalin.sample.start;

import io.ddd4j.javalin.sample.bootstrap.CatalogApplication;
import io.javalin.Javalin;
import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import org.eclipse.microprofile.config.ConfigProvider;

import java.util.Map;
import java.util.Objects;

/** Quarkus 管理 CDI、ORM 和事务，Javalin 提供交易接口。 */
@ApplicationScoped
public class PanacheApplication {
    /** CDI 生命周期入口。 */
    public PanacheApplication() {
    }

    private Javalin app;

    void start(@Observes StartupEvent event) {
        Map<String, String> env = System.getenv();
        if (!"panache".equals(env.get("CATALOG_STORE"))) {
            throw new IllegalArgumentException("增强应用只接受 CATALOG_STORE=panache");
        }
        String url = ConfigProvider.getConfig().getValue("quarkus.datasource.jdbc.url", String.class);
        if (!url.equals(env.get("CATALOG_JDBC_URL"))) {
            throw new IllegalArgumentException("Panache 和交易必须使用同一专用演示库");
        }
        String mode = env.getOrDefault("CATALOG_MODE", "plain");
        String port = env.getOrDefault("CATALOG_PORT", "7070");
        app = CatalogApplication.start(new String[]{mode, port}, env);
    }

    void stop(@Observes ShutdownEvent event) {
        if (Objects.nonNull(app)) {
            app.stop();
        }
    }
}
