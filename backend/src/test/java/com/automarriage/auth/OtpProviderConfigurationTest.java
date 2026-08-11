package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.automarriage.PostgresIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

@SpringBootTest(properties = "app.auth.development-otp-enabled=false")
@Import(OtpProviderConfigurationTest.ExternalProviderConfiguration.class)
class OtpProviderConfigurationTest extends PostgresIntegrationTest {
  @Autowired OtpProvider otpProvider;

  @Test
  void externalProductionProviderReplacesTheUnavailableFallback() {
    assertThat(otpProvider).isInstanceOf(ExternalOtpProvider.class);
  }

  @TestConfiguration
  static class ExternalProviderConfiguration {
    @Bean
    OtpProvider externalOtpProvider() {
      return new ExternalOtpProvider();
    }
  }

  static final class ExternalOtpProvider implements OtpProvider {
    @Override
    public Delivery send(String mobileNumber, UUID challengeRef, OtpVerifier verifier) {
      return new Delivery(ProviderReference.fromProvider("external"), verifier.hash("654321"));
    }

    @Override
    public boolean verify(String mobileNumber, UUID challengeRef, ProviderReference providerReference, String suppliedOtp) {
      return true;
    }
  }
}
