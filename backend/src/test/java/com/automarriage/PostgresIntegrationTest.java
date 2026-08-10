package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

public abstract class PostgresIntegrationTest {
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
}

@SpringBootTest
class PostgresIntegrationTestSmokeTest extends PostgresIntegrationTest {
  @Autowired JdbcTemplate jdbc;

  @Test
  void flywayCreatesPersistentPrototypeTables() {
    assertThat(jdbc.queryForObject(
        "select count(*) from information_schema.tables "
            + "where table_schema='public' and table_name in "
            + "('users','marriage_applications','application_history','certificates',"
            + "'operation_idempotency','otp_challenges','auth_sessions')",
        Integer.class)).isEqualTo(7);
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
  }
}
