package com.classtrack.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.DriverManager;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.StandardEnvironment;

class DatabaseConfigTest {
  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withInitializer(
              context -> {
                // Never inherit a developer's live DB credentials or active profiles in these
                // tests.
                var sources = context.getEnvironment().getPropertySources();
                sources.remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
                sources.remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
                new ConfigDataApplicationContextInitializer().initialize(context);
              })
          .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class))
          .withUserConfiguration(DatabaseConfig.class);

  private ApplicationContextRunner configured(String profile) {
    return runner.withPropertyValues(
        "spring.profiles.active=" + profile,
        "DB_URL=jdbc:mysql://example.invalid:17388/defaultdb",
        "DB_USERNAME=test-user",
        "DB_PASSWORD=test-only-placeholder");
  }

  @Test
  void devKeepsLocalDefaultsButRequiresAPassword() {
    runner
        .withPropertyValues("spring.profiles.active=dev", "DB_PASSWORD=test-only-placeholder")
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              var source = context.getBean(HikariDataSource.class);
              assertThat(source.getJdbcUrl()).contains("localhost:3306/classtrack_db");
              assertThat(source.getUsername()).isEqualTo("root");
              assertThat(context.getEnvironment().getProperty("springdoc.api-docs.enabled"))
                  .isEqualTo("true");
              assertThat(source.getHikariPoolMXBean()).isNull();
            });
    runner
        .withPropertyValues("spring.profiles.active=dev")
        .run(context -> assertThat(context).hasFailed());
  }

  @ParameterizedTest
  @ValueSource(strings = {"dev", "cloud", "prod"})
  void everyProfileHonorsDatabaseAndPoolEnvironmentOverrides(String profile) {
    configured(profile)
        .withPropertyValues("DB_POOL_MAX_SIZE=3", "DB_POOL_MIN_IDLE=0")
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              var source = context.getBean(HikariDataSource.class);
              assertThat(source.getJdbcUrl())
                  .isEqualTo("jdbc:mysql://example.invalid:17388/defaultdb");
              assertThat(source.getUsername()).isEqualTo("test-user");
              assertThat(source.getPassword()).isEqualTo("test-only-placeholder");
              assertThat(source.getMaximumPoolSize()).isEqualTo(3);
              assertThat(source.getMinimumIdle()).isZero();
              assertThat(source.getPoolName()).isEqualTo("ClassTrackPool");
              assertThat(source.getHikariPoolMXBean()).isNull();
            });
  }

  @ParameterizedTest
  @ValueSource(strings = {"cloud", "prod"})
  void cloudAndProdRequireExplicitConfiguration(String profile) {
    runner
        .withPropertyValues("spring.profiles.active=" + profile)
        .run(context -> assertThat(context).hasFailed());
    configured(profile)
        .withPropertyValues("DB_PASSWORD=")
        .run(context -> assertThat(context).hasFailed());
  }

  @Test
  void noProfileHasNoImplicitLocalCredentials() {
    runner.run(context -> assertThat(context).hasFailed());
  }

  @ParameterizedTest
  @ValueSource(strings = {"cloud", "prod"})
  void cloudAndProdRequireTlsEvenWhenUrlOmitsSslMode(String profile) {
    configured(profile)
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              var source = context.getBean(HikariDataSource.class);
              var properties =
                  DriverManager.getDriver(source.getJdbcUrl())
                      .getPropertyInfo(source.getJdbcUrl(), source.getDataSourceProperties());
              assertThat(
                      Arrays.stream(properties)
                          .filter(p -> "sslMode".equals(p.name))
                          .map(p -> p.value))
                  .containsExactly("REQUIRED");
              assertThat(source.getHikariPoolMXBean()).isNull();
            });
  }

  @ParameterizedTest
  @ValueSource(strings = {"DISABLED", "PREFERRED"})
  void urlCannotDowngradeTls(String mode) {
    configured("cloud")
        .withPropertyValues("DB_URL=jdbc:mysql://example.invalid:17388/defaultdb?sslMode=" + mode)
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              assertEffectiveTls(context.getBean(HikariDataSource.class), "REQUIRED");
            });
  }

  @ParameterizedTest
  @ValueSource(strings = {"DISABLED", "PREFERRED"})
  void rejectsUnencryptedDatasourceOverride(String mode) {
    configured("prod")
        .withPropertyValues("DB_SSL_MODE=" + mode)
        .run(context -> assertThat(context).hasFailed());
  }

  @ParameterizedTest
  @ValueSource(strings = {"REQUIRED", "VERIFY_CA", "VERIFY_IDENTITY"})
  void acceptsAndPreservesEncryptedModes(String mode) {
    configured("prod")
        .withPropertyValues(
            "DB_SSL_MODE=" + mode,
            "DB_URL=jdbc:mysql://example.invalid:17388/defaultdb?sslMode=" + mode)
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              assertEffectiveTls(context.getBean(HikariDataSource.class), mode);
            });
  }

  private static void assertEffectiveTls(HikariDataSource source, String expected)
      throws Exception {
    var properties =
        DriverManager.getDriver(source.getJdbcUrl())
            .getPropertyInfo(source.getJdbcUrl(), source.getDataSourceProperties());
    assertThat(Arrays.stream(properties).filter(p -> "sslMode".equals(p.name)).map(p -> p.value))
        .containsExactly(expected);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"mysql://example.invalid/defaultdb", "jdbc:mysqlx://example.invalid/defaultdb"})
  void rejectsServiceUriAndXProtocol(String url) {
    configured("cloud")
        .withPropertyValues("DB_URL=" + url)
        .run(context -> assertThat(context).hasFailed());
  }

  @Test
  void rejectsDevCombinedWithProd() {
    configured("dev,prod").run(context -> assertThat(context).hasFailed());
  }

  @Test
  void rejectsPoolTooSmallForNestedAttachmentTransactions() {
    configured("cloud")
        .withPropertyValues("DB_POOL_MAX_SIZE=1")
        .run(context -> assertThat(context).hasFailed());
  }

  @Test
  void catalystPortWinsAndProdDisablesDocsAndSqlLogging() {
    configured("prod")
        .withPropertyValues(
            "X_ZOHO_CATALYST_LISTEN_PORT=9000", "PORT=8081", "API_DOCS_ENABLED=true")
        .run(
            context -> {
              assertThat(context).hasNotFailed();
              var environment = context.getEnvironment();
              assertThat(environment.getProperty("server.port")).isEqualTo("9000");
              assertThat(environment.getProperty("server.address")).isEqualTo("0.0.0.0");
              assertThat(environment.getProperty("springdoc.api-docs.enabled")).isEqualTo("false");
              assertThat(environment.getProperty("springdoc.swagger-ui.enabled"))
                  .isEqualTo("false");
              assertThat(environment.getProperty("spring.jpa.show-sql")).isEqualTo("false");
              assertThat(environment.getProperty("logging.level.org.hibernate.SQL"))
                  .isEqualTo("OFF");
              assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto"))
                  .isEqualTo("validate");
              assertThat(environment.getProperty("spring.flyway.clean-disabled")).isEqualTo("true");
            });
  }
}
