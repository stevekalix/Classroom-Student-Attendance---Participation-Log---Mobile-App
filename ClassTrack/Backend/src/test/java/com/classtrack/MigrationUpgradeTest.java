package com.classtrack;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

@SpringBootTest(properties = {"spring.mail.username=", "spring.mail.password="})
class MigrationUpgradeTest extends IsolatedMySqlTest {
  @Autowired DataSource source;

  @Test
  void upgradeFromV5RetainsLegacyStudentsAttendanceAndNotes() throws Exception {
    // A separately created schema is used; never clean or migrate an application database.
    String name = "classtrack_test_migration_" + UUID.randomUUID().toString().replace("-", "");
    try (var connection = source.getConnection()) {
      var create = connection.createStatement();
      create.execute(
          "CREATE DATABASE " + name + " CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
      String url =
          connection
              .getMetaData()
              .getURL()
              .replaceFirst("/classtrack_test_[a-zA-Z0-9_]+", "/" + name);
      var pool = source.unwrap(com.zaxxer.hikari.HikariDataSource.class);
      var ds = new DriverManagerDataSource(url, pool.getUsername(), pool.getPassword());
      try {
        Flyway.configure()
            .dataSource(ds)
            .locations("classpath:db/migration")
            .target("5")
            .load()
            .migrate();
        var jdbc = new JdbcTemplate(ds);
        jdbc.update(
            "INSERT INTO teachers(id,full_name,email,password_hash,role,created_at,updated_at)"
                + " VALUES (1,'Migration"
                + " teacher','migration@example.test','unused-test-hash','TEACHER',NOW(),NOW())");
        jdbc.update(
            "INSERT INTO"
                + " students(id,teacher_id,full_name,roll_id,class_name,subject_group,enrollment_date,is_active,created_at,updated_at)"
                + " VALUES (1,1,'Existing student','OLD01','Existing"
                + " class','Science','2026-01-01',1,NOW(),NOW())");
        jdbc.update(
            "INSERT INTO attendance(id,student_id,attendance_date,status,created_at,updated_at)"
                + " VALUES (1,1,'2026-11-01','LATE',NOW(),NOW())");
        jdbc.update(
            "INSERT INTO"
                + " progress_notes(id,student_id,teacher_id,category,content,created_at,updated_at)"
                + " VALUES (1,1,1,'GENERAL','Original note text',NOW(),NOW())");
        var flyway = Flyway.configure().dataSource(ds).locations("classpath:db/migration").load();
        flyway.migrate();
        flyway.validate();
        assertEquals(
            "OLD01", jdbc.queryForObject("SELECT roll_id FROM students WHERE id=1", String.class));
        assertEquals(
            "LATE", jdbc.queryForObject("SELECT status FROM attendance WHERE id=1", String.class));
        assertNull(jdbc.queryForObject("SELECT session_id FROM attendance WHERE id=1", Long.class));
        assertEquals(
            "Original note text",
            jdbc.queryForObject("SELECT content FROM progress_notes WHERE id=1", String.class));
        assertNull(
            jdbc.queryForObject(
                "SELECT maximum_marks FROM progress_notes WHERE id=1", java.math.BigDecimal.class));
        assertEquals(
            1, jdbc.queryForObject("SELECT COUNT(*) FROM classroom_memberships", Integer.class));
        assertEquals(
            "Existing class", jdbc.queryForObject("SELECT name FROM classrooms", String.class));
      } finally {
        if (!name.matches("classtrack_test_migration_[a-f0-9]{32}"))
          throw new IllegalStateException("Invalid isolated schema");
        create.execute("DROP DATABASE " + name);
      }
    }
  }
}
