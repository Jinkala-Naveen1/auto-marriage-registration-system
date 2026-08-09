package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;

import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.StaleApplicationVersionException;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EndToEndApiTest extends PostgresIntegrationTest {
  @LocalServerPort int port;
  @Autowired TestRestTemplate http;
  @MockitoSpyBean JdbcApplicationRepository applications;

  @Test void citizenCorrectionResubmissionApprovalAndVerification() {
    String citizen = login("9876543210");
    String registrar = login("9000000000");
    var payload = new LinkedHashMap<String,Object>();
    payload.put("brideName", "Anita Rao");
    payload.put("brideDateOfBirth", LocalDate.now().minusYears(25).toString());
    payload.put("groomName", "Rahul Kumar");
    payload.put("groomDateOfBirth", LocalDate.now().minusYears(27).toString());
    payload.put("marriageDate", LocalDate.now().minusDays(2).toString());
    payload.put("venue", "Hyderabad");
    payload.put("address", "Telangana");
    payload.put("witnesses", List.of(
        Map.of("name","Witness One","mobileNumber","9111111111","address","Hyderabad"),
        Map.of("name","Witness Two","mobileNumber","9222222222","address","Hyderabad")));
    payload.put("documentTypes", List.of("BRIDE_ID","GROOM_ID","WITNESS_ID","MARRIAGE_PHOTO"));
    var created = post("/api/applications", payload, citizen);
    String id = (String) created.get("id");
    assertThat(post("/api/applications/"+id+"/submit", Map.of(), citizen)).containsEntry("status","SUBMITTED");
    assertThat(post("/api/registrar/applications/"+id+"/request-correction",
        Map.of("reason","Correct venue"), registrar)).containsEntry("status","CORRECTION_REQUESTED");
    assertThat(post("/api/applications/"+id+"/submit", Map.of(), citizen)).containsEntry("status","SUBMITTED");
    var approved = post("/api/registrar/applications/"+id+"/approve", Map.of(), registrar);
    assertThat(approved).containsEntry("status","APPROVED");
    var certificate = get("/api/applications/"+id+"/certificate", citizen);
    String code = (String) certificate.get("verificationCode");
    assertThat(get("/api/certificates/verify/"+code, null)).containsEntry("applicationId", id);
  }

  @Test void incompleteApplicationCannotBeSubmittedAndCitizenCannotApprove() {
    String citizen = login("9888888888");
    var created = post("/api/applications", Map.of("brideName","A"), citizen);
    String id = (String) created.get("id");
    assertThat(exchange("/api/applications/"+id+"/submit", HttpMethod.POST, Map.of(), citizen).getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(exchange("/api/registrar/applications/"+id+"/approve", HttpMethod.POST, Map.of(), citizen).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);
  }

  @Test void putPersistsEditableFieldsAcrossReload() {
    String citizen = login("9777777777");
    var created = post("/api/applications", Map.of("brideName","Anita","venue","Hyderabad"), citizen);
    String id = (String) created.get("id");

    var updated = exchange(
        "/api/applications/"+id, HttpMethod.PUT, Map.of("brideName","Anita Rao"), citizen);

    assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(updated.getBody()).containsEntry("brideName","Anita Rao");
    assertThat(updated.getBody()).containsEntry("version",1);
    assertThat(get("/api/applications/"+id, citizen)).isEqualTo(updated.getBody());
  }

  @Test void putProtectsServerOwnedFields() {
    String citizen = login("9555555555");
    var created = post("/api/applications", Map.of("brideName","Anita","venue","Hyderabad"), citizen);
    String id = (String) created.get("id");
    var body = new LinkedHashMap<String,Object>();
    body.put("brideName","Anita Rao");
    body.put("id","attacker-id");
    body.put("applicationNumber","MAR-ATTACKER");
    body.put("ownerId",UUID.randomUUID().toString());
    body.put("status","APPROVED");
    body.put("history",List.of(Map.of("to","APPROVED")));
    body.put("createdAt","2000-01-01T00:00:00Z");
    body.put("updatedAt","2000-01-01T00:00:00Z");
    body.put("version",99);

    var updated = exchange("/api/applications/"+id, HttpMethod.PUT, body, citizen);

    assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(updated.getBody()).containsEntry("brideName","Anita Rao");
    assertThat(updated.getBody()).containsEntry("id",created.get("id"));
    assertThat(updated.getBody()).containsEntry("applicationNumber",created.get("applicationNumber"));
    assertThat(updated.getBody()).containsEntry("ownerId",created.get("ownerId"));
    assertThat(updated.getBody()).containsEntry("status","DRAFT");
    assertThat(updated.getBody()).containsEntry("history",created.get("history"));
    assertThat(updated.getBody()).containsEntry("createdAt",created.get("createdAt"));
    assertThat(updated.getBody()).containsEntry("version",1);
    assertThat(updated.getBody().get("updatedAt")).isNotEqualTo("2000-01-01T00:00:00Z");
  }

  @Test void stalePutReturnsConflictWithTheRequiredMessage() {
    String citizen = login("9666666666");
    var created = post("/api/applications", Map.of("brideName","Anita"), citizen);
    String id = (String) created.get("id");
    doThrow(new StaleApplicationVersionException()).when(applications).updatePayload(
        eq(UUID.fromString(id)),anyLong(),anyMap(),any());

    var response = exchange(
        "/api/applications/"+id, HttpMethod.PUT, Map.of("brideName","Anita Rao"), citizen);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    assertThat(response.getBody()).containsEntry(
        "message","Application was modified by another request");
  }

  private String login(String mobile) {
    return (String) post("/api/auth/verify-otp", Map.of("mobileNumber",mobile,"otp","123456"), null).get("token");
  }
  private Map post(String path, Object body, String token) {
    return exchange(path, HttpMethod.POST, body, token).getBody();
  }
  private Map get(String path, String token) { return exchange(path, HttpMethod.GET, null, token).getBody(); }
  private ResponseEntity<Map> exchange(String path, HttpMethod method, Object body, String token) {
    var headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    if (token != null) headers.setBearerAuth(token);
    if (method == HttpMethod.PUT) headers.setIfMatch("\"0\"");
    return http.exchange("http://localhost:"+port+path, method, new HttpEntity<>(body,headers), Map.class);
  }
}
