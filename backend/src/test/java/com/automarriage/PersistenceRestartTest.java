package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

class PersistenceRestartTest extends PostgresIntegrationTest {
  @Test
  void userApplicationHistoryAndCertificateSurviveAContextRestart() {
    String userId;
    String applicationId;
    String applicationNumber;
    String verificationCode;
    List<Map<String, Object>> history;

    try (var first = startContext()) {
      var store = first.getBean(Store.class);
      var citizenLogin = store.login("9444444444", "123456");
      var citizen = store.user("Bearer " + citizenLogin.get("token"));
      var registrarLogin = store.login("9000000000", "123456");
      var registrar = store.user("Bearer " + registrarLogin.get("token"));

      var created = store.create(citizen, completeApplication());
      applicationId = (String) created.get("id");
      applicationNumber = (String) created.get("applicationNumber");
      userId = (String) citizenLogin.get("userId");
      store.submit(citizen, applicationId);
      var approved = store.decide(registrar, applicationId, "approve", null);
      history = history(approved);
      verificationCode = (String) store.certificate(citizen, applicationId).get("verificationCode");
    }

    try (var second = startContext()) {
      var store = second.getBean(Store.class);
      var login = store.login("9444444444", "123456");
      var citizen = store.user("Bearer " + login.get("token"));
      var reloaded = store.get(citizen, applicationId);

      assertThat(login).containsEntry("userId", userId);
      assertThat(reloaded)
          .containsEntry("id", applicationId)
          .containsEntry("applicationNumber", applicationNumber)
          .containsEntry("status", "APPROVED")
          .containsEntry("history", history);
      assertThat(store.verify(verificationCode))
          .containsEntry("applicationId", applicationId)
          .containsEntry("verificationCode", verificationCode);
    }
  }

  private ConfigurableApplicationContext startContext() {
    return new SpringApplicationBuilder(Application.class)
        .web(WebApplicationType.NONE)
        .run(
            "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
            "--spring.datasource.username=" + POSTGRES.getUsername(),
            "--spring.datasource.password=" + POSTGRES.getPassword());
  }

  private static Map<String, Object> completeApplication() {
    var payload = new LinkedHashMap<String, Object>();
    payload.put("brideName", "Restart Bride");
    payload.put("brideDateOfBirth", LocalDate.now().minusYears(25).toString());
    payload.put("groomName", "Restart Groom");
    payload.put("groomDateOfBirth", LocalDate.now().minusYears(27).toString());
    payload.put("marriageDate", LocalDate.now().minusDays(2).toString());
    payload.put("venue", "Hyderabad");
    payload.put("address", "Telangana");
    payload.put("witnesses", List.of(
        Map.of("name", "Witness One"), Map.of("name", "Witness Two")));
    payload.put(
        "documentTypes", List.of("BRIDE_ID", "GROOM_ID", "WITNESS_ID", "MARRIAGE_PHOTO"));
    return payload;
  }

  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> history(Map<String, Object> application) {
    return (List<Map<String, Object>>) application.get("history");
  }
}
