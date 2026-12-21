package com.planova.backend;

import com.zaxxer.hikari.HikariDataSource;
import java.nio.file.*;
import java.util.*;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.*;
import org.springframework.core.env.*;

@Configuration(proxyBeanMethods = false)
class DatabasePolicy {
    static final String CLOUD = "jdbc:postgresql://aws-0-ap-southeast-2.pooler.supabase.com:5432/postgres";
    static final String ADMIN = "postgres.itdmhmhczkyqnhyimaay";
    static final String LOCAL = "jdbc:postgresql://127.0.0.1:5433/planova";
    static final String TEST = "jdbc:postgresql://127.0.0.1:5434/planova_test";

    static void require(boolean ok) {
        if (!ok) throw new IllegalStateException("Unsafe database configuration");
    }

    static HikariDataSource pool(String profile, String url, String user, String password, String cert) {
        require(password != null && !password.isBlank() && !password.startsWith("YOUR_"));
        var pool = new HikariDataSource();
        switch (profile) {
            case "dev" -> {
                require((CLOUD.equals(url) || (CLOUD + "?sslmode=verify-full").equals(url)) && ADMIN.equals(user));
                require(cert != null && Path.of(cert).isAbsolute() && Files.isRegularFile(Path.of(cert))
                        && Files.isReadable(Path.of(cert)));
                pool.addDataSourceProperty("sslmode", "verify-full");
                pool.addDataSourceProperty("sslrootcert", cert);
            }
            case "local" -> require(LOCAL.equals(url) && "planova".equals(user));
            case "test" -> require(TEST.equals(url) && "planova_test".equals(user));
            default -> throw new IllegalStateException("Select dev, local or test");
        }
        pool.setJdbcUrl(url);
        pool.setUsername(user);
        pool.setPassword(password);
        return pool;
    }

    // Run after test context customizers and before singleton initialization.
    @Bean
    static BeanFactoryPostProcessor databaseGuard(ConfigurableEnvironment env) {
        return factory -> {
            try (var ignored = checkedPool(env)) { /* lazy pool, no JDBC */ }
        };
    }

    @Bean
    HikariDataSource dataSource(ConfigurableEnvironment env) {
        return checkedPool(env);
    }

    static HikariDataSource checkedPool(ConfigurableEnvironment env) {
        String[] active = env.getActiveProfiles();
        require(active.length == 1);
        String profile = active[0];
        require(profile.equals(env.getProperty("spring.profiles.active", profile)));
        require(profile.equals("test") == (DatabasePolicy.class.getResource("/application-test.yaml") != null));
        // @ActiveProfiles may mask a conflicting JSON, JVM or environment selection.
        for (var source : env.getPropertySources()) {
            Object requested = source.getProperty("spring.profiles.active");
            if (requested != null) require(profile.equals(requested.toString()));
        }
        validateSettings(env, profile);
        String prefix = (profile.equals("dev") ? "CLOUD" : profile.toUpperCase(Locale.ROOT)) + "_DB_";
        for (String field : List.of("url","username","password")) {
            String value = System.getenv(prefix + field.toUpperCase(Locale.ROOT));
            require(value != null && value.equals(env.getProperty("spring.datasource." + field)));
        }
        return pool(profile, System.getenv(prefix+"URL"), System.getenv(prefix+"USERNAME"),
                System.getenv(prefix+"PASSWORD"), System.getenv(prefix+"SSL_ROOT_CERT"));
    }

    static void validateSettings(ConfigurableEnvironment env, String profile) {
        Map<String,String> fixed = Map.of(
            "spring.flyway.enabled", String.valueOf(!profile.equals("dev")),
            "spring.flyway.clean-disabled", "true",
            "spring.flyway.baseline-on-migrate", "false",
            "spring.flyway.locations", "classpath:db/migration",
            "spring.jpa.hibernate.ddl-auto", "validate",
            "spring.jpa.open-in-view", "false",
            "spring.jpa.properties.hibernate.jdbc.time_zone", "UTC");
        fixed.forEach((key,value) -> require(value.equals(env.getProperty(key))));
        for (String key : List.of("spring.flyway.url", "spring.flyway.user", "spring.flyway.password",
                "spring.datasource.jndi-name", "spring.jpa.generate-ddl",
                "spring.jpa.properties.hibernate.hbm2ddl.auto",
                "spring.jpa.properties.jakarta.persistence.schema-generation.database.action")) {
            require(!env.containsProperty(key));
        }
        for (var source : env.getPropertySources()) {
            if (!(source instanceof EnumerablePropertySource<?> properties)) continue;
            for (String key : properties.getPropertyNames()) {
                String flat = key.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
                if (flat.matches("(spring(datasource|flyway|jpa|sqlinit|jta|liquibase)|hibernate|jakartapersistence|flyway).*")) {
                    require(fixed.containsKey(key) || key.matches("spring[.]datasource[.](url|username|password)"));
                }
            }
        }
    }
}
