package com.automarriage.evidence;

import static com.automarriage.evidence.DeclarationType.BOTH_PARTIES_CONSENT;
import static com.automarriage.evidence.DeclarationType.INFORMATION_ACCURATE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.PostgresIntegrationTest;
import com.automarriage.auth.AuthenticatedPrincipal;
import com.automarriage.auth.ClientType;
import com.automarriage.persistence.JdbcApplicationRepository;
import com.automarriage.persistence.JdbcUserRepository;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
class DeclarationServiceTest extends PostgresIntegrationTest {
  private static final Instant NOW = Instant.parse("2026-08-11T10:15:30Z");

  @Autowired DeclarationService service;
  @Autowired JdbcApplicationRepository applications;
  @Autowired JdbcUserRepository users;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearData() {
    jdbc.update("delete from application_history");
    jdbc.update("delete from marriage_applications");
  }

  @Test
  void partialDeclarationsAreRejectedWithoutPersistingAnAcceptance() {
    var owner = users.findOrCreateCitizen("9777777721");
    var application = applications.create(owner, TestDrafts.payload("Bride"), NOW);

    assertThatThrownBy(() -> service.acceptAll(principal(owner), application.id(),
        new AcceptDeclarationsRequest(Set.of(INFORMATION_ACCURATE))))
        .isInstanceOf(EvidenceException.class)
        .extracting("code").isEqualTo("DECLARATION_REQUIRED");
    assertThat(jdbc.queryForObject("select count(*) from application_declarations where application_id = ?",
        Integer.class, application.id())).isZero();
  }

  @Test
  void citizenAcceptsBothDeclarationsAsOneCompleteSet() {
    var owner = users.findOrCreateCitizen("9777777722");
    var application = applications.create(owner, TestDrafts.payload("Bride"), NOW);

    var accepted = service.acceptAll(principal(owner), application.id(),
        new AcceptDeclarationsRequest(Set.of(INFORMATION_ACCURATE, BOTH_PARTIES_CONSENT)));

    assertThat(accepted).extracting(DeclarationResponse::type)
        .containsExactly(BOTH_PARTIES_CONSENT, INFORMATION_ACCURATE);
    assertThat(accepted).extracting(DeclarationResponse::acceptedBy).containsOnly(owner.id());
  }

  @Test
  void anotherCitizenCannotDiscoverOrAcceptDeclarationsForAnApplication() {
    var owner = users.findOrCreateCitizen("9777777723");
    var other = users.findOrCreateCitizen("9777777724");
    var application = applications.create(owner, TestDrafts.payload("Bride"), NOW);

    assertThatThrownBy(() -> service.acceptAll(principal(other), application.id(),
        new AcceptDeclarationsRequest(DeclarationType.required())))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
  }

  private static AuthenticatedPrincipal principal(com.automarriage.persistence.UserRecord user) {
    return new AuthenticatedPrincipal(user.id(), user.mobileNumber(), user.role(), UUID.randomUUID(),
        ClientType.MOBILE);
  }
}
