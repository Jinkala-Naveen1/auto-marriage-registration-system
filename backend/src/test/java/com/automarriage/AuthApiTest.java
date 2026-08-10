package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthApiTest extends PostgresIntegrationTest {
  @LocalServerPort int port;
  @Autowired TestRestTemplate http;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearAuthenticationData() {
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
  }

  @Test void deprecatedMobileVerifyReturnsCitizenSession() {
    var response = http.postForEntity(url("/api/auth/verify-otp"),
        Map.of("mobileNumber", "9876543210", "otp", "123456"), Map.class);
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).containsEntry("role", "CITIZEN");
    var headers = new HttpHeaders();
    headers.setBearerAuth((String) response.getBody().get("token"));
    var me = http.exchange(url("/api/me"), HttpMethod.GET, new HttpEntity<>(headers), Map.class);
    assertThat(me.getBody()).containsEntry("mobileNumber", "9876543210");
  }

  @Test void seededMobileNumberIsRegistrarAndWrongOtpIsRejected() {
    var registrar = http.postForEntity(url("/api/auth/verify-otp"),
        Map.of("mobileNumber", "9000000000", "otp", "123456"), Map.class);
    assertThat(registrar.getBody()).containsEntry("role", "REGISTRAR");
    var rejected = http.postForEntity(url("/api/auth/verify-otp"),
        Map.of("mobileNumber", "9876543210", "otp", "111111"), Map.class);
    assertThat(rejected.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }

  private String url(String path) { return "http://localhost:" + port + path; }
}
