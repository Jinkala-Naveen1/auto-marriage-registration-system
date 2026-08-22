package com.automarriage;

import static org.assertj.core.api.Assertions.assertThat;

import com.automarriage.api.ApplicationHistoryItem;
import com.automarriage.auth.AuthenticationService;
import com.automarriage.auth.AuthProperties;
import com.automarriage.auth.ClientType;
import com.automarriage.auth.CredentialHasher;
import com.automarriage.auth.OtpChallengeService;
import com.automarriage.auth.RequestSourceKey;
import com.automarriage.auth.SessionCredentials;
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
    String citizenCredential;
    List<ApplicationHistoryItem> history;

    try (var first = startContext()) {
      clearAuthenticationData(first);
      var store = first.getBean(Store.class);
      var citizenSession = login(first, "9444444444");
      var citizen = store.user(citizenSession.principal());
      var registrar = store.user(login(first, "9000000000").principal());

      var owner = first.getBean(UserRepository.class).findById(java.util.UUID.fromString(citizen.id())).orElseThrow();
      var created = first.getBean(ApplicationRepository.class).create(owner, completeApplication(), Instant.now());
      prepareSubmissionRequirements(first, owner, created.id());
      applicationId = created.id().toString();
      applicationNumber = created.applicationNumber();
      userId = citizen.id();
      citizenCredential = citizenSession.sessionCredential();
      store.submit(citizen, applicationId, 0L, "restart-submit-key");
      acceptAllEvidence(first, created.id());
      var approved = store.decide(registrar, applicationId, "approve", null);
      history = approved.history();
      verificationCode = (String) store.certificate(citizen, applicationId).get("verificationCode");
    }

    try (var second = startContext()) {
      var store = second.getBean(Store.class);
      var citizen = store.user(second.getBean(AuthenticationService.class).resolve(citizenCredential));
      var replay = store.submit(citizen, applicationId, 0L, "restart-submit-key");
      var reloaded = store.get(citizen, applicationId);

      assertThat(citizen.id()).isEqualTo(userId);
      assertThat(reloaded.id().toString()).isEqualTo(applicationId);
      assertThat(reloaded.applicationNumber()).isEqualTo(applicationNumber);
      assertThat(reloaded.status()).isEqualTo("APPROVED");
      assertThat(replay.status()).isEqualTo("SUBMITTED");
      assertThat(replay.version()).isEqualTo(1L);
      assertThat(reloaded.history()).isEqualTo(history);
      assertThat(store.verify(verificationCode))
          .containsEntry("applicationId", applicationId)
          .containsEntry("verificationCode", verificationCode);
      assertThat(second.getBean(com.automarriage.evidence.EvidenceRepository.class)
          .findAll(java.util.UUID.fromString(applicationId))).hasSize(6)
          .allMatch(item -> item.status() == com.automarriage.evidence.EvidenceStatus.ACCEPTED);
      assertThat(second.getBean(com.automarriage.evidence.DeclarationRepository.class)
          .findAll(java.util.UUID.fromString(applicationId))).hasSize(2);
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

  private static SessionCredentials login(ConfigurableApplicationContext context, String mobileNumber) {
    var properties = context.getBean(AuthProperties.class);
    var hasher = context.getBean(CredentialHasher.class);
    var challenge = context.getBean(OtpChallengeService.class).issue(
        mobileNumber,
        ClientType.MOBILE,
        RequestSourceKey.fromTrustedInput("restart-test:" + mobileNumber, hasher, properties));
    return context.getBean(AuthenticationService.class).verify(challenge.challengeRef(), "123456");
  }

  private static void clearAuthenticationData(ConfigurableApplicationContext context) {
    var jdbc = context.getBean(org.springframework.jdbc.core.JdbcTemplate.class);
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
  }

  private static void prepareSubmissionRequirements(
      ConfigurableApplicationContext context,
      com.automarriage.persistence.UserRecord owner,
      java.util.UUID applicationId) {
    var evidence = context.getBean(com.automarriage.evidence.EvidenceRepository.class);
    var declarations = context.getBean(com.automarriage.evidence.DeclarationRepository.class);
    var now = Instant.now();
    for (var type : com.automarriage.evidence.EvidenceType.values()) {
      evidence.provide(applicationId, type, type.name().toLowerCase() + ".pdf",
          "restart-reference-" + type.name(), 0, now);
    }
    declarations.acceptAll(applicationId, owner.id(),
        com.automarriage.evidence.DeclarationType.required(), now);
  }

  private static void acceptAllEvidence(ConfigurableApplicationContext context, java.util.UUID applicationId) {
    var evidence = context.getBean(com.automarriage.evidence.EvidenceRepository.class);
    var now = Instant.now();
    for (var type : com.automarriage.evidence.EvidenceType.values()) {
      evidence.review(applicationId, type, com.automarriage.evidence.EvidenceStatus.ACCEPTED, null, 1, now);
    }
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
