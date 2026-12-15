package io.ddd4j.javalin.sample.catalog;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CatalogApplicationTest {

    @Test
    void rejectsUnknownModeAndBadPortBeforeOpeningDatabase() {
        assertThatThrownBy(() -> CatalogApplication.start(new String[]{"typo"}, Map.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("mode");
        assertThatThrownBy(() -> CatalogApplication.start(new String[]{"plain", "65536"}, Map.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("port");
    }

    @Test
    void failsClosedWhenSampleConfigurationIsMissingOrTargetsAnotherDatabase() {
        assertThatThrownBy(() -> CatalogApplication.start(new String[]{"plain"}, Map.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("CATALOG_JDBC_URL");
        assertThatThrownBy(() -> CatalogApplication.start(new String[]{"cqrs"},
                Map.of("CATALOG_JDBC_URL", "jdbc:mysql://localhost/orders")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("ddd4j_catalog");
        assertThatThrownBy(() -> CatalogApplication.start(new String[]{"plain"},
                Map.of("CATALOG_JDBC_URL", "jdbc:mysql://localhost/ddd4j_catalog", "CATALOG_STORE", "typo")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("CATALOG_STORE");
        Map<String, String> database = Map.of("CATALOG_JDBC_URL", "jdbc:mysql://127.0.0.1:3306/ddd4j_catalog",
                "CATALOG_DB_USER", "sample", "CATALOG_DB_PASSWORD", "test-only");
        for (String mode : new String[]{"shiro", "satoken"}) {
            assertThatThrownBy(() -> CatalogApplication.start(new String[]{mode}, database))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("CATALOG_WRITER_PASSWORD");
        }
    }
}
