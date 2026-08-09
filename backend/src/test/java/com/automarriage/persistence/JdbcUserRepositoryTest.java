package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.persistence.JdbcUserRepository;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class JdbcUserRepositoryTest extends PostgresIntegrationTest {
  @Autowired JdbcUserRepository repository;
  @Autowired JdbcTemplate jdbc;
  @Autowired TestRestTemplate http;
  @LocalServerPort int port;

  @Test
  void seedsRegistrarWithTheSamePersistentIdentityOnRepeatedCalls() {
    var first = repository.seedRegistrar("9000000000");
    var second = repository.seedRegistrar("9000000000");

    assertThat(first.role()).isEqualTo("REGISTRAR");
    assertThat(first.id()).isEqualTo(second.id());
  }

  @Test
  void createsCitizenWithTheSamePersistentIdentityOnRepeatedCalls() {
    var first = repository.findOrCreateCitizen("9876543210");
    var second = repository.findOrCreateCitizen("9876543210");

    assertThat(first.role()).isEqualTo("CITIZEN");
    assertThat(first.id()).isEqualTo(second.id());
    assertThat(repository.findById(first.id())).contains(first);
  }

  @Test
  void refusesToOverwriteAnExistingCitizenAsRegistrar() {
    repository.findOrCreateCitizen("9876543211");

    assertThatThrownBy(() -> repository.seedRegistrar("9876543211"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("User already has role CITIZEN");
  }

  @Test
  void loginReusesThePersistedCitizenIdentityWhileItsTokenStaysInMemory() {
    var first = login("9876543212");
    var second = login("9876543212");

    assertThat(first.getBody()).containsEntry("userId", second.getBody().get("userId"));
    assertThat(jdbc.queryForObject(
        "select count(*) from users where mobile_number = '9876543212'", Integer.class)).isEqualTo(1);
  }

  private org.springframework.http.ResponseEntity<Map> login(String mobileNumber) {
    var response = http.postForEntity(
        "http://localhost:" + port + "/api/auth/verify-otp",
        Map.of("mobileNumber", mobileNumber, "otp", "123456"), Map.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    return response;
  }
}
