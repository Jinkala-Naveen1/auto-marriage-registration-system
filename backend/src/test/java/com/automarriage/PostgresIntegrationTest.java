package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

public abstract class PostgresIntegrationTest {
  @Autowired JdbcTemplate jdbc;

  static {
    System.setProperty("api.version", "1.41");
  }

  static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

  static {
    POSTGRES.start();
  }

  @DynamicPropertySource
  static void postgresProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
  }

  @BeforeEach
  void clearAuthenticationState() {
    if (jdbc == null) {
      return;
    }
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
  }
}

@SpringBootTest
class PostgresIntegrationTestSmokeTest extends PostgresIntegrationTest {
  @Autowired JdbcTemplate jdbc;
  @Autowired DataSource dataSource;

  @Test
  void flywayCreatesPersistentPrototypeTables() {
    assertThat(jdbc.queryForObject(
        "select count(*) from information_schema.tables "
            + "where table_schema='public' and table_name in "
            + "('users','marriage_applications','application_history','certificates',"
            + "'operation_idempotency','otp_challenges','auth_sessions','application_documents',"
            + "'application_declarations')",
        Integer.class)).isEqualTo(9);
  }

  @Test
  void flywayCreatesAuthenticationExpiryCleanupIndexes() {
    assertThat(jdbc.queryForList("select indexname from pg_indexes where schemaname = 'public' "
            + "and indexname in ('otp_challenges_expires_at_idx', "
            + "'auth_sessions_idle_expires_at_idx', 'auth_sessions_absolute_expires_at_idx')"))
        .extracting(index -> (String) index.get("indexname"))
        .containsExactlyInAnyOrder(
            "otp_challenges_expires_at_idx",
            "auth_sessions_idle_expires_at_idx",
            "auth_sessions_absolute_expires_at_idx");
    assertThat(indexDefinition("otp_challenges_expires_at_idx")).contains("(expires_at)");
    assertThat(indexDefinition("auth_sessions_idle_expires_at_idx"))
        .contains("(idle_expires_at)");
    assertThat(indexDefinition("auth_sessions_absolute_expires_at_idx"))
        .contains("(absolute_expires_at)");
  }

  @Test
  void flywayCreatesEvidenceAndDeclarationIndexes() {
    assertThat(jdbc.queryForList("select indexname from pg_indexes where schemaname = 'public' "
            + "and indexname in ('application_documents_application_id_idx', "
            + "'application_documents_status_idx')"))
        .extracting(index -> (String) index.get("indexname"))
        .containsExactlyInAnyOrder(
            "application_documents_application_id_idx", "application_documents_status_idx");
    assertThat(indexDefinition("application_documents_application_id_idx")).contains("(application_id)");
    assertThat(indexDefinition("application_documents_status_idx")).contains("(status)");
  }

  @Test
  void flywayUpgradesOriginalV3SchemaWithAuthenticationFollowUpMigrations() {
    String schema = "task2_original_v3_upgrade";
    jdbc.execute("drop schema if exists " + schema + " cascade");
    try {
      var original = flyway(schema, "classpath:db/upgrade/original-v3");
      assertThat(original.migrate().migrationsExecuted).isEqualTo(3);

      var current = flyway(schema, "classpath:db/migration");
      assertThat(current.migrate().migrationsExecuted).isEqualTo(6);
      assertThat(current.info().current().getVersion().getVersion()).isEqualTo("9");
    } finally {
      jdbc.execute("drop schema if exists " + schema + " cascade");
    }
  }

  @Test
  void flywayUpgradesOriginalV1SchemaThroughV7() {
    String schema = "task2_original_v1_upgrade";
    jdbc.execute("drop schema if exists " + schema + " cascade");
    try {
      var original = flyway(schema, "classpath:db/migration", "1");
      assertThat(original.migrate().migrationsExecuted).isEqualTo(1);
      assertThat(original.info().current().getVersion().getVersion()).isEqualTo("1");

      var current = flyway(schema, "classpath:db/migration");
      assertThat(current.migrate().migrationsExecuted).isEqualTo(8);
      assertThat(current.info().current().getVersion().getVersion()).isEqualTo("9");
    } finally {
      jdbc.execute("drop schema if exists " + schema + " cascade");
    }
  }

  private String indexDefinition(String indexName) {
    return jdbc.queryForObject("select indexdef from pg_indexes where schemaname = 'public' "
        + "and indexname = ?", String.class, indexName);
  }

  private Flyway flyway(String schema, String location) {
    return Flyway.configure()
        .dataSource(dataSource)
        .schemas(schema)
        .defaultSchema(schema)
        .createSchemas(true)
        .locations(location)
        .load();
  }

  private Flyway flyway(String schema, String location, String target) {
    return Flyway.configure()
        .dataSource(dataSource)
        .schemas(schema)
        .defaultSchema(schema)
        .createSchemas(true)
        .locations(location)
        .target(target)
        .load();
  }
}
