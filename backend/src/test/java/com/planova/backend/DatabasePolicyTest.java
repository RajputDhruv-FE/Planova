package com.planova.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;

class DatabasePolicyTest {
    @ParameterizedTest
    @ValueSource(strings={DatabasePolicy.CLOUD, DatabasePolicy.LOCAL, DatabasePolicy.TEST+"?options=x",
        "jdbc:postgresql://127.0.0.1:5434,localhost/planova_test", "jdbc:postgresql://localhost:5434/planova_test"})
    void rejectsBeforePoolCreation(String url) {
        assertThrows(IllegalStateException.class, () -> DatabasePolicy.pool("test",url,"planova_test","fixture",null));
    }

    @Test void certificateWithSpaces(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        var cert = java.nio.file.Files.createFile(dir.resolve("fixture ca.crt"));
        try (var pool = DatabasePolicy.pool("dev", DatabasePolicy.CLOUD, DatabasePolicy.ADMIN,
                "fixture", cert.toString())) {
            assertEquals("verify-full", pool.getDataSourceProperties().getProperty("sslmode"));
            assertEquals(cert.toString(), pool.getDataSourceProperties().getProperty("sslrootcert"));
            assertNull(pool.getHikariPoolMXBean());
        }
    }

    @Test void cloudTls() {
        assertThrows(IllegalStateException.class, () -> DatabasePolicy.pool("dev", DatabasePolicy.CLOUD+"?sslmode=require",
                DatabasePolicy.ADMIN,"fixture","."));
        assertThrows(IllegalStateException.class, () -> DatabasePolicy.pool("dev", DatabasePolicy.CLOUD,
                DatabasePolicy.ADMIN,"fixture",null));
    }

    @ParameterizedTest
    @ValueSource(strings={"dev","local","prod","","test,dev"})
    void testClasspath(String profiles) {
        var env = new MockEnvironment();
        if (!profiles.isEmpty()) env.setActiveProfiles(profiles.split(","));
        assertThrows(IllegalStateException.class, () -> DatabasePolicy.checkedPool(env));
    }
}
