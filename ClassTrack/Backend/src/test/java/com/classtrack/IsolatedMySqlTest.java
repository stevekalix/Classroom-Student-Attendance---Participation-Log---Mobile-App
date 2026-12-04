package com.classtrack;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.mysql.MySQLContainer;

abstract class IsolatedMySqlTest {
 static MySQLContainer mysql;
 @DynamicPropertySource static void config(DynamicPropertyRegistry r) {
 String url=System.getenv("TEST_DB_URL");
 if(url==null) { mysql=new MySQLContainer("mysql:8.0.42");mysql.start();r.add("spring.datasource.url",mysql::getJdbcUrl);r.add("spring.datasource.username",mysql::getUsername);r.add("spring.datasource.password",mysql::getPassword); }
 else {
 if(!url.matches("jdbc:mysql://[^/]+/classtrack_test_[a-zA-Z0-9_]+(\\?.*)?")) throw new IllegalArgumentException("Only isolated classtrack_test_* schemas are allowed");
 r.add("spring.datasource.url",()->url);r.add("spring.datasource.username",()->System.getenv().getOrDefault("TEST_DB_USERNAME","root"));r.add("spring.datasource.password",()->System.getenv().getOrDefault("TEST_DB_PASSWORD","root123"));
 }
 r.add("springdoc.api-docs.enabled",()->true);
 r.add("app.jwt.secret",()->"isolated-test-signing-secret-32-bytes-minimum");
 }
}
