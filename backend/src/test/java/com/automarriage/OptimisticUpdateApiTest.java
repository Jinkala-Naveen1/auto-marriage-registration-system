package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OptimisticUpdateApiTest extends PostgresIntegrationTest {
  @LocalServerPort int port;
  @Autowired TestRestTemplate http;

  @Test
  void quotedVersionAllowsOneUpdateAndRejectsAStaleRetry() {
    String token = login("9333333331");
    var created = post("/api/applications", draft("First"), token);
    String id = (String) created.get("id");

    var first = put(id, draft("Updated"), token, "\"0\"");
    var stale = put(id, draft("Stale"), token, "\"0\"");

    assertThat(first.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(first.getBody()).containsEntry("version", 1);
    var bride = (Map<?, ?>) ((Map<?, ?>) first.getBody().get("draft")).get("bride");
    assertThat(bride.get("legalName")).isEqualTo("Updated");
    assertThat(stale.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
  }

  @Test
  void missingIfMatchReturnsPreconditionRequired() {
    String token = login("9333333332");
    var created = post("/api/applications", draft("First"), token);

    var response = put(
        (String) created.get("id"), draft("Updated"), token, null);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PRECONDITION_REQUIRED);
  }

  @Test
  void malformedIfMatchReturnsBadRequest() {
    String token = login("9333333333");
    var created = post("/api/applications", draft("First"), token);

    var response = put(
        (String) created.get("id"), draft("Updated"), token, "0");

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
  }

  @Test
  void outOfRangeIfMatchReturnsBadRequest() {
    String token = login("9333333334");
    var created = post("/api/applications", draft("First"), token);

    var response = put(
        (String) created.get("id"),
        draft("Updated"),
        token,
        "\"9223372036854775808\"");

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
  }

  private static Map<String, Object> draft(String brideName) {
    return Map.of("schemaVersion", 1, "bride", Map.of("legalName", brideName));
  }

  private String login(String mobile) {
    return (String) post(
        "/api/auth/verify-otp", Map.of("mobileNumber", mobile, "otp", "123456"), null)
        .get("token");
  }

  private Map post(String path, Object body, String token) {
    return exchange(path, HttpMethod.POST, body, token, null).getBody();
  }

  private ResponseEntity<Map> put(String id, Object body, String token, String ifMatch) {
    return exchange("/api/applications/" + id, HttpMethod.PUT, body, token, ifMatch);
  }

  private ResponseEntity<Map> exchange(
      String path, HttpMethod method, Object body, String token, String ifMatch) {
    var headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    if (token != null) headers.setBearerAuth(token);
    if (ifMatch != null) headers.setIfMatch(ifMatch);
    return http.exchange(
        "http://localhost:" + port + path,
        method,
        new HttpEntity<>(body, headers),
        Map.class);
  }
}
