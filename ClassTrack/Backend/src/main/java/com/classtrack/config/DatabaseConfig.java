package com.classtrack.config;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Set;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/** Checks the driver's effective TLS setting before Flyway or JPA opens a connection. */
@Configuration(proxyBeanMethods = false)
public class DatabaseConfig {
  @Bean
  static BeanPostProcessor encryptedDatabaseConnection(Environment environment) {
    boolean cloud = environment.acceptsProfiles(Profiles.of("cloud", "prod"));
    if (cloud && environment.acceptsProfiles(Profiles.of("dev"))) {
      throw new IllegalStateException(
          "Choose dev, cloud or prod; do not combine dev with cloud/prod");
    }
    return new BeanPostProcessor() {
      @Override
      public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (bean instanceof HikariDataSource source) {
          validate(source, cloud);
        }
        return bean;
      }
    };
  }

  static void validate(HikariDataSource source, boolean cloud) {
    String url = source.getJdbcUrl();
    if (url == null || !url.startsWith("jdbc:mysql://")) {
      throw new IllegalStateException("DB_URL must use the standard jdbc:mysql:// protocol");
    }
    if (source.getUsername() == null
        || source.getUsername().isBlank()
        || source.getUsername().equals("${DB_USERNAME}")
        || source.getPassword() == null
        || source.getPassword().isBlank()
        || source.getPassword().equals("${DB_PASSWORD}")) {
      throw new IllegalStateException("DB_USERNAME and DB_PASSWORD must be supplied");
    }
    if (source.getMaximumPoolSize() < 2) {
      throw new IllegalStateException(
          "DB_POOL_MAX_SIZE must be at least 2 for attachment transactions");
    }
    if (!cloud) return;
    try {
      var properties =
          DriverManager.getDriver(url).getPropertyInfo(url, source.getDataSourceProperties());
      String sslMode =
          Arrays.stream(properties)
              .filter(property -> "sslMode".equals(property.name))
              .map(property -> property.value)
              .findFirst()
              .orElse("");
      if (!Set.of("REQUIRED", "VERIFY_CA", "VERIFY_IDENTITY").contains(sslMode)) {
        throw new IllegalStateException(
            "Cloud/prod requires sslMode=REQUIRED, VERIFY_CA or VERIFY_IDENTITY");
      }
    } catch (SQLException exception) {
      // Driver exception messages can contain connection details; do not expose them.
      throw new IllegalStateException("Unable to validate the MySQL connection configuration");
    }
  }
}
