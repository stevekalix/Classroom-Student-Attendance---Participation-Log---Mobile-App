import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Properties;
import java.util.Set;

/** Read-only cloud diagnostics. Does not start Spring, Flyway, jobs or a connection pool. */
public class CheckDatabase {
  public static void main(String[] args) {
    try {
      check();
    } catch (SQLException exception) {
      // Do not print driver messages, URLs or credentials.
      System.err.printf(
          "Database check failed (SQLState %s, vendor code %d).%n",
          exception.getSQLState(), exception.getErrorCode());
      System.err.println(
          "Check credentials, service status, TLS settings and Aiven's IP allowlist.");
      System.exit(1);
    } catch (IllegalArgumentException exception) {
      System.err.println(exception.getMessage());
      System.exit(1);
    }
  }

  private static void check() throws SQLException {
    String url = required("DB_URL");
    if (!url.startsWith("jdbc:mysql://")) {
      throw new IllegalArgumentException("DB_URL must start with jdbc:mysql://");
    }
    Properties properties = new Properties();
    properties.setProperty("user", required("DB_USERNAME"));
    properties.setProperty("password", required("DB_PASSWORD"));
    properties.setProperty("sslMode", System.getenv().getOrDefault("DB_SSL_MODE", "REQUIRED"));
    properties.setProperty("connectTimeout", "10000");
    properties.setProperty("socketTimeout", "15000");
    properties.setProperty("connectionTimeZone", "UTC");
    String mode =
        Arrays.stream(DriverManager.getDriver(url).getPropertyInfo(url, properties))
            .filter(property -> "sslMode".equals(property.name))
            .map(property -> property.value)
            .findFirst()
            .orElse("");
    if (!Set.of("REQUIRED", "VERIFY_CA", "VERIFY_IDENTITY").contains(mode)) {
      throw new IllegalArgumentException("Cloud diagnostics require an encrypted MySQL connection");
    }

    try (Connection connection = DriverManager.getConnection(url, properties)) {
      connection.setReadOnly(true);
      String cipher = status(connection, "SHOW SESSION STATUS LIKE 'Ssl_cipher'");
      if (cipher.isBlank()) {
        throw new IllegalArgumentException("The database connection is not encrypted");
      }
      System.out.println("Connection: OK (read-only check; no migrations or data writes)");
      System.out.println(
          "TLS version: " + status(connection, "SHOW SESSION STATUS LIKE 'Ssl_version'"));
      System.out.println("TLS cipher: " + cipher);

      long maxConnections = number(connection, "SELECT @@global.max_connections");
      long maxUserConnections = number(connection, "SELECT @@session.max_user_connections");
      long waitTimeout = number(connection, "SELECT @@session.wait_timeout");
      long netReadTimeout = number(connection, "SELECT @@session.net_read_timeout");
      long netWriteTimeout = number(connection, "SELECT @@session.net_write_timeout");
      System.out.println("Server max_connections: " + maxConnections);
      System.out.println(
          "Account max_user_connections (0 = no separate cap): " + maxUserConnections);
      System.out.println(
          "Server Threads_connected (includes this check): "
              + status(connection, "SHOW GLOBAL STATUS LIKE 'Threads_connected'"));
      System.out.println("Session wait_timeout seconds: " + waitTimeout);
      System.out.println(
          "Session net_read_timeout / net_write_timeout seconds: "
              + netReadTimeout
              + " / "
              + netWriteTimeout);
      System.out.println(
          "Existing schema tables: "
              + number(
                  connection,
                  "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema ="
                      + " DATABASE()"));
      System.out.println(
          "Flyway history present: "
              + (number(
                      connection,
                      "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema ="
                          + " DATABASE() AND table_name = 'flyway_schema_history'")
                  > 0));

      long pool = setting("DB_POOL_MAX_SIZE", 5);
      long replicas = setting("DB_APP_INSTANCES", 1);
      long reserve = setting("DB_CONNECTION_RESERVE", 5);
      long lifetime = setting("DB_MAX_LIFETIME_MS", 1800000);
      long idle = setting("DB_IDLE_TIMEOUT_MS", 600000);
      long available =
          maxUserConnections == 0 ? maxConnections : Math.min(maxConnections, maxUserConnections);
      System.out.printf(
          "Connection budget: %d per instance x %d instance(s) + %d reserved = %d / %d%n",
          pool, replicas, reserve, pool * replicas + reserve, available);
      if (pool < 2 || pool * replicas + reserve > available) {
        throw new IllegalArgumentException(
            "Adjust pool size/replica count to fit the service connection limit");
      }
      if (lifetime == 0
          || lifetime >= (waitTimeout - 60) * 1000
          || idle == 0
          || idle >= (waitTimeout - 60) * 1000) {
        throw new IllegalArgumentException(
            "Set max lifetime and idle timeout at least one minute below wait_timeout");
      }
      System.out.println("Pool budget and MySQL idle timeout: OK for the supplied instance count");
      System.out.println(
          "Also account for other clients and any shorter hosting/network idle timeout.");
    }
  }

  private static long number(Connection connection, String query) throws SQLException {
    try (var statement = connection.createStatement()) {
      statement.setQueryTimeout(10);
      try (ResultSet result = statement.executeQuery(query)) {
        if (!result.next()) throw new SQLException("No diagnostic result");
        return result.getLong(1);
      }
    }
  }

  private static String status(Connection connection, String query) throws SQLException {
    try (var statement = connection.createStatement()) {
      statement.setQueryTimeout(10);
      try (ResultSet result = statement.executeQuery(query)) {
        return result.next() ? result.getString(2) : "";
      }
    }
  }

  private static String required(String name) {
    String value = System.getenv(name);
    if (value == null || value.isBlank()) throw new IllegalArgumentException(name + " is required");
    return value;
  }

  private static long setting(String name, long fallback) {
    String value = System.getenv(name);
    if (value == null || value.isBlank()) return fallback;
    try {
      long number = Long.parseLong(value);
      if (number < 0) throw new NumberFormatException();
      return number;
    } catch (NumberFormatException exception) {
      throw new IllegalArgumentException(name + " must be a nonnegative integer");
    }
  }
}
