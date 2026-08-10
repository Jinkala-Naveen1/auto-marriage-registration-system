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
  private final CredentialHasher hasher;
  private final String otpHashPepper;

  public DevelopmentOtpProvider(CredentialHasher hasher, AuthProperties properties) {
    this.hasher = hasher;
    otpHashPepper = properties.otpHashPepper();
  }

  @Override
  public Delivery send(String mobileNumber, UUID challengeRef) {
    return new Delivery(
        "development-" + challengeRef,
        hasher.hash(otpHashPepper + ":" + challengeRef + ":" + DEVELOPMENT_OTP));
  }

  @Override
  public boolean verify(String mobileNumber, UUID challengeRef, String suppliedOtp) {
    return MessageDigest.isEqual(
        DEVELOPMENT_OTP.getBytes(StandardCharsets.UTF_8),
        suppliedOtp.getBytes(StandardCharsets.UTF_8));
  }
}
