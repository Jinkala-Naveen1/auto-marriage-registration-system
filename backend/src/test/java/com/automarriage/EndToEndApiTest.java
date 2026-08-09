package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EndToEndApiTest extends PostgresIntegrationTest {
  @LocalServerPort int port;
  @Autowired TestRestTemplate http;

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
    return http.exchange("http://localhost:"+port+path, method, new HttpEntity<>(body,headers), Map.class);
  }
}
