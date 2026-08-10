package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.automarriage.PostgresIntegrationTest;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
@Import(AuthenticationConcurrencyTest.BarrierProviderConfiguration.class)
class AuthenticationConcurrencyTest extends PostgresIntegrationTest {
  @Autowired AuthenticationService service;
  @Autowired OtpChallengeService challenges;
  @Autowired CredentialHasher hasher;
  @Autowired JdbcTemplate jdbc;

  @BeforeEach
  void clearAuthenticationData() {
    jdbc.update("delete from auth_sessions");
    jdbc.update("delete from otp_challenges");
  }

  @Test
  void concurrentVerificationCreatesOneSessionAndConsumesTheChallengeOnce() throws Exception {
    var challenge = challenges.issue("9876543217", ClientType.MOBILE, source("concurrent"));

    try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
      var outcomes = executor.invokeAll(List.<Callable<String>>of(
          () -> verificationOutcome(service, challenge.challengeRef()),
          () -> verificationOutcome(service, challenge.challengeRef())))
          .stream().map(result -> {
            try {
              return result.get();
            } catch (Exception exception) {
              throw new AssertionError(exception);
            }
          }).toList();

      assertThat(outcomes).containsExactlyInAnyOrder("VERIFIED", "INVALID_OTP");
    }
    assertThat(jdbc.queryForObject("select count(*) from auth_sessions", Integer.class)).isEqualTo(1);
  }

  private String verificationOutcome(AuthenticationService service, java.util.UUID challengeRef) {
    try {
      service.verify(challengeRef, "123456");
      return "VERIFIED";
    } catch (AuthenticationException exception) {
      return exception.code();
    }
  }

  private RequestSourceKey source(String value) {
    return RequestSourceKey.fromTrustedInput(value, hasher, AuthProperties.defaults());
  }

  @TestConfiguration
  static class BarrierProviderConfiguration {
    @Bean
    @Primary
    OtpProvider barrierOtpProvider() {
      return new BarrierOtpProvider(2);
    }
  }

  private static final class BarrierOtpProvider implements OtpProvider {
    private final CyclicBarrier verificationBarrier;

    private BarrierOtpProvider(int parties) {
      verificationBarrier = new CyclicBarrier(parties);
    }

    @Override
    public Delivery send(String mobileNumber, java.util.UUID challengeRef, OtpVerifier verifier) {
      return new Delivery(
          ProviderReference.fromProvider("barrier-" + challengeRef), verifier.hash("123456"));
    }

    @Override
    public boolean verify(
        String mobileNumber,
        java.util.UUID challengeRef,
        ProviderReference providerReference,
        String suppliedOtp) {
      try {
        verificationBarrier.await();
      } catch (Exception exception) {
        throw new IllegalStateException(exception);
      }
      return "123456".equals(suppliedOtp);
    }
  }
}
