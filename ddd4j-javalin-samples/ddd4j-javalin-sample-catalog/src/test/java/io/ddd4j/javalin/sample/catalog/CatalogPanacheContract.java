package io.ddd4j.javalin.sample.catalog;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.testcontainers.containers.MySQLContainer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** 单独运行增强包，避免主机 classpath 上的普通 Hibernate 掩盖缺失的 Panache 增强。 */
class CatalogPanacheContract {
    private static final Pattern START = Pattern.compile("ddd4j-javalin started on http://127\\.0\\.0\\.1:(\\d+)");

    @Test
    void verifyPackagedServer(@TempDir Path temporary) throws Exception {
        Path jar = Path.of("../ddd4j-javalin-sample-panache/target/quarkus-app/quarkus-run.jar").toAbsolutePath();
        assertThat(jar).as("先构建当前版本的 Panache 示例").isRegularFile();
        try (MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0.36")
                .withDatabaseName("ddd4j_catalog").withTmpFs(Map.of("/var/lib/mysql", "rw,size=768m"))) {
            mysql.start();
            Path log = temporary.resolve("panache.log");
            ProcessBuilder launcher = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java")
                    .toString(), "-jar", jar.toString()).redirectErrorStream(true).redirectOutput(log.toFile());
            launcher.environment().putAll(Map.of("CATALOG_STORE", "panache", "CATALOG_JDBC_URL", mysql.getJdbcUrl(),
                    "CATALOG_DB_USER", mysql.getUsername(), "CATALOG_DB_PASSWORD", mysql.getPassword(),
                    "CATALOG_MODE", "plain", "CATALOG_PORT", "0"));
            Process process = launcher.start();
            try {
                CatalogHttpIT.verifyManagement(awaitPort(process, log), "panache");
            } finally {
                process.destroy();
                if (!process.waitFor(20, TimeUnit.SECONDS)) {
                    process.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
                }
            }
        }
    }

    private static int awaitPort(Process process, Path log) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (process.isAlive() && System.nanoTime() < deadline) {
            Matcher match = START.matcher(Files.readString(log));
            if (match.find()) {
                return Integer.parseInt(match.group(1));
            }
            TimeUnit.MILLISECONDS.sleep(200);
        }
        throw new IllegalStateException("增强应用未就绪，请检查启动配置和数据库连通性");
    }
}
