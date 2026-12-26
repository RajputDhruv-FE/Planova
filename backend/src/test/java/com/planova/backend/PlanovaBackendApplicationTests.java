package com.planova.backend;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.beans.factory.annotation.Autowired;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class PlanovaBackendApplicationTests {
    @Autowired ConfigurableEnvironment environment;

    private static final ThreadLocal<String> dynamicUrl = new ThreadLocal<>();

    @org.springframework.test.context.DynamicPropertySource
    static void register(org.springframework.test.context.DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> dynamicUrl.get() == null
                ? System.getenv("TEST_DB_URL") : dynamicUrl.get());
    }

    @Test void dynamicOverride() {
        try {
            dynamicUrl.set(DatabasePolicy.CLOUD);
            assertThrows(IllegalStateException.class, () -> DatabasePolicy.checkedPool(environment));
        } finally {
            dynamicUrl.remove();
        }
    }

    static java.util.stream.Stream<org.junit.jupiter.params.provider.Arguments> matrix() {
        return java.util.stream.Stream.of("spring.datasource.url", "spring.datasource.username",
                "spring.datasource.password", "spring.flyway.url", "spring.flyway.user",
                "spring.flyway.password", "spring.flyway.enabled", "spring.profiles.active",
                "spring.datasource.hikari.data-source-properties.sslmode",
                "spring.datasource.hikari.jdbc-url", "spring.jpa.hibernate.ddl-auto",
                "spring.jpa.properties.hibernate.hbm2ddl.auto", "spring.sql.init.mode",
                "spring.jpa.properties.jakarta.persistence.schema-generation.database.action")
                .flatMap(key -> java.util.stream.Stream.of("environment","json","jvm","cli")
                        .map(source -> org.junit.jupiter.params.provider.Arguments.of(source,key)));
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.MethodSource("matrix")
    void rejectTransport(String source, String key) {
        var copy = new StandardEnvironment();
        copy.setActiveProfiles("test");
        copy.merge(environment);
        copy.getPropertySources().remove("configurationProperties");
        copy.getPropertySources().remove("Dynamic Test Properties");
        DatabasePolicy.checkedPool(copy).close();
        String value = switch(key) {
            case "spring.flyway.enabled" -> "false";
            case "spring.profiles.active" -> "dev";
            case "spring.datasource.url", "spring.flyway.url" -> DatabasePolicy.CLOUD;
            default -> "create";
        };
        var sources = copy.getPropertySources();
        switch (source) {
            case "environment" -> sources.addFirst(new SystemEnvironmentPropertySource("override",
                    Map.of(key.toUpperCase(java.util.Locale.ROOT).replace('.','_').replace('-','_'),value)));
            case "cli" -> sources.addFirst(new SimpleCommandLinePropertySource("--"+key+"="+value));
            case "jvm" -> {
                var properties = new java.util.Properties();
                properties.setProperty(key,value);
                sources.addFirst(new PropertiesPropertySource("systemProperties", properties));
            }
            case "json" -> {
                sources.addFirst(new SystemEnvironmentPropertySource("jsonInput",
                        Map.of("SPRING_APPLICATION_JSON", "{\""+key+"\":\""+value+"\"}")));
                new org.springframework.boot.support.SpringApplicationJsonEnvironmentPostProcessor()
                        .postProcessEnvironment(copy, new org.springframework.boot.SpringApplication(PlanovaBackendApplication.class));
            }
        }
        assertThrows(IllegalStateException.class, () -> DatabasePolicy.checkedPool(copy));
    }

    @ParameterizedTest
    @ValueSource(strings={"spring.flyway.enabled","spring.flyway.url","spring.flyway.user",
        "spring.flyway.password","spring.jpa.hibernate.ddl-auto","spring.jpa.generate-ddl",
        "spring.datasource.hikari.data-source-properties.sslfactory",
        "spring.datasource.hikari.data-source-properties.sslmode",
        "spring.jpa.properties.hibernate.hbm2ddl.auto","spring.sql.init.mode"})
    void rejectCloudMutation(String key) {
        var copy = new StandardEnvironment();
        copy.merge(environment);
        copy.getPropertySources().remove("configurationProperties");
        copy.getPropertySources().addFirst(new MapPropertySource("dev", Map.of("spring.flyway.enabled","false")));
        DatabasePolicy.validateSettings(copy, "dev");
        copy.getPropertySources().addFirst(new MapPropertySource("unsafe", Map.of(key,
                key.equals("spring.flyway.enabled") ? "true" : "update")));
        assertThrows(IllegalStateException.class, () -> DatabasePolicy.validateSettings(copy,"dev"));
    }

    @ParameterizedTest
    @ValueSource(strings={"spring.datasource.url", "spring.flyway.url", "spring.jpa.hibernate.ddl-auto"})
    void guardStopsRefreshBeforeDatabaseBeans(String key) {
        try (var context = new org.springframework.context.annotation.AnnotationConfigApplicationContext()) {
            var env = context.getEnvironment();
            env.setActiveProfiles("test");
            env.merge(environment);
            env.getPropertySources().remove("configurationProperties");
            env.getPropertySources().remove("Dynamic Test Properties");
            DatabasePolicy.checkedPool(env).close();
            env.getPropertySources().addFirst(new MapPropertySource("unsafe", Map.of(key,
                    key.endsWith("url") ? "jdbc:postgresql://127.0.0.1:1/invalid" : "create")));
            var attempted = new java.util.ArrayList<String>();
            context.getBeanFactory().addBeanPostProcessor(
                    new org.springframework.beans.factory.config.InstantiationAwareBeanPostProcessor() {
                        @Override public Object postProcessBeforeInstantiation(Class<?> type, String name) {
                            if (javax.sql.DataSource.class.isAssignableFrom(type)
                                    || org.flywaydb.core.Flyway.class.isAssignableFrom(type)) {
                                attempted.add(name);
                                throw new AssertionError("Database bean created before validation");
                            }
                            return null;
                        }
                    });
            context.register(DatabasePolicy.class);
            context.registerBean(org.flywaydb.core.Flyway.class, () -> org.flywaydb.core.Flyway.configure().load());
            var failure = assertThrows(IllegalStateException.class, context::refresh);
            assertEquals("Unsafe database configuration", failure.getMessage());
            assertTrue(attempted.isEmpty());
        }
    }

    @Test void contextLoads() {
        try (var pool = DatabasePolicy.checkedPool(environment)) {
            assertEquals(DatabasePolicy.TEST, pool.getJdbcUrl());
        }
    }

    @ParameterizedTest
    @ValueSource(strings={"spring.datasource.url","spring.datasource.username","spring.datasource.password",
        "spring.datasource.hikari.jdbc-url","spring.flyway.url","spring.flyway.user","spring.flyway.password",
        "spring.flyway.enabled","spring.jpa.hibernate.ddl-auto","spring.jpa.properties.hibernate.hbm2ddl.auto",
        "spring.jpa.properties.jakarta.persistence.schema-generation.database.action","SPRING_FLYWAY_URL"})
    void rejectsOverridesBeforeOpeningPool(String key) {
        var copy = new StandardEnvironment();
        copy.setActiveProfiles("test");
        copy.merge(environment);
        copy.getPropertySources().remove("configurationProperties");
        copy.getPropertySources().remove("Dynamic Test Properties");
        DatabasePolicy.checkedPool(copy).close();
        copy.getPropertySources().addFirst(new MapPropertySource("override", Map.of(key,"create")));
        assertThrows(IllegalStateException.class, () -> DatabasePolicy.checkedPool(copy));
    }
}
