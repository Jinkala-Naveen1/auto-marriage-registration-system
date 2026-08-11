package com.automarriage.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "app.auth", name = "development-otp-enabled", havingValue = "true")
public final class DevelopmentOtpProvider implements OtpProvider {
  private static final String DEVELOPMENT_OTP = "123456";
  @Override
  public Delivery send(String mobileNumber, UUID challengeRef, OtpVerifier verifier) {
    return new Delivery(
        ProviderReference.fromProvider("development-" + challengeRef), verifier.hash(DEVELOPMENT_OTP));
  }

  @Override
  public boolean verify(
      String mobileNumber, UUID challengeRef, ProviderReference providerReference, String suppliedOtp) {
    return MessageDigest.isEqual(
        DEVELOPMENT_OTP.getBytes(StandardCharsets.UTF_8),
        suppliedOtp.getBytes(StandardCharsets.UTF_8));
  }
}
