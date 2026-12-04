package com.classtrack;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.mysql.MySQLContainer;

abstract class IsolatedMySqlTest {
    static final String SIGNING_KEY = "isolated-test-signing-secret-32-bytes-minimum";

    private static class DockerDatabase {
        static final MySQLContainer INSTANCE = new MySQLContainer("mysql:8.0.42");
        static { INSTANCE.start(); }
    }

    @DynamicPropertySource
    static void config(DynamicPropertyRegistry properties) {
        String url = System.getenv("TEST_DB_URL");
        if (url == null) {
            var mysql = DockerDatabase.INSTANCE;
            properties.add("spring.datasource.url",mysql::getJdbcUrl);
            properties.add("spring.datasource.username",mysql::getUsername);
            properties.add("spring.datasource.password",mysql::getPassword);
        } else {
            if (!url.matches("jdbc:mysql://[^/]+/classtrack_test_[a-zA-Z0-9_]+(\\?.*)?"))
                throw new IllegalArgumentException("Only isolated classtrack_test_* schemas are allowed");
            properties.add("spring.datasource.url", () -> url);
            properties.add("spring.datasource.username", () -> System.getenv().getOrDefault("TEST_DB_USERNAME","root"));
            properties.add("spring.datasource.password", () -> System.getenv().getOrDefault("TEST_DB_PASSWORD","root123"));
        }
        properties.add("springdoc.api-docs.enabled", () -> true);
        properties.add("app.jwt.secret", () -> SIGNING_KEY);
    }
}
