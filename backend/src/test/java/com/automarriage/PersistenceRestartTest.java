package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;

import com.automarriage.api.ApplicationHistoryItem;
import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.ApplicationPayload;
import com.automarriage.draft.MarriageDetailsDraft;
import com.automarriage.draft.PartyDraft;
import com.automarriage.draft.WitnessDraft;
import com.automarriage.persistence.ApplicationRepository;
import com.automarriage.persistence.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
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
    List<ApplicationHistoryItem> history;

    try (var first = startContext()) {
      var store = first.getBean(Store.class);
      var citizenLogin = store.login("9444444444", "123456");
      var citizen = store.user("Bearer " + citizenLogin.get("token"));
      var registrarLogin = store.login("9000000000", "123456");
      var registrar = store.user("Bearer " + registrarLogin.get("token"));

      var owner = first.getBean(UserRepository.class).findById(java.util.UUID.fromString(citizen.id())).orElseThrow();
      var created = first.getBean(ApplicationRepository.class).create(owner, completeApplication(), Instant.now());
      applicationId = created.id().toString();
      applicationNumber = created.applicationNumber();
      userId = (String) citizenLogin.get("userId");
      store.submit(citizen, applicationId, 0L, "restart-submit-key");
      var approved = store.decide(registrar, applicationId, "approve", null);
      history = approved.history();
      verificationCode = (String) store.certificate(citizen, applicationId).get("verificationCode");
    }

    try (var second = startContext()) {
      var store = second.getBean(Store.class);
      var login = store.login("9444444444", "123456");
      var citizen = store.user("Bearer " + login.get("token"));
      var replay = store.submit(citizen, applicationId, 0L, "restart-submit-key");
      var reloaded = store.get(citizen, applicationId);

      assertThat(login).containsEntry("userId", userId);
      assertThat(reloaded.id().toString()).isEqualTo(applicationId);
      assertThat(reloaded.applicationNumber()).isEqualTo(applicationNumber);
      assertThat(reloaded.status()).isEqualTo("APPROVED");
      assertThat(replay.status()).isEqualTo("SUBMITTED");
      assertThat(replay.version()).isEqualTo(1L);
      assertThat(reloaded.history()).isEqualTo(history);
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

  private static ApplicationPayload completeApplication() {
    var draft = new ApplicationDraft(1, null,
        new PartyDraft("Restart Bride", LocalDate.now().minusYears(25), null, null, null),
        new PartyDraft("Restart Groom", LocalDate.now().minusYears(27), null, null, null),
        new MarriageDetailsDraft(LocalDate.now().minusDays(2), "Telangana", "Hyderabad", null, null),
        List.of(new WitnessDraft(null, "Witness One", null, null, null),
            new WitnessDraft(null, "Witness Two", null, null, null)), null);
    var documents = new ObjectMapper().valueToTree(
        List.of("BRIDE_ID", "GROOM_ID", "WITNESS_ID", "MARRIAGE_PHOTO"));
    return new ApplicationPayload(draft, Map.of("documentTypes", documents));
  }
}
