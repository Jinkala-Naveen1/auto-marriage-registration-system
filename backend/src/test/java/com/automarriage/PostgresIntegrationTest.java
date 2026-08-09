package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
abstract class PostgresIntegrationTest {
  static {
    System.setProperty("api.version", "1.41");
  }

  @Container
  static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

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
            + "('users','marriage_applications','application_history','certificates')",
        Integer.class)).isEqualTo(4);
  }
}
