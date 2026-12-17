package io.ddd4j.javalin.sample.start;

import io.ddd4j.javalin.sample.testkit.CatalogScenarios;
import org.junit.jupiter.api.Test;

class CatalogHostIT {
    @Test
    void packagedApplicationServesTrades() throws Exception {
        CatalogScenarios.run("satoken", "mybatisplus", SaTokenApplication.class.getName());
    }
}
