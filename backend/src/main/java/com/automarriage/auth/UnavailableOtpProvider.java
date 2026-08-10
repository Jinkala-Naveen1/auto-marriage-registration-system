package com.automarriage.auth;

import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
    prefix = "app.auth",
    name = "development-otp-enabled",
    havingValue = "false",
    matchIfMissing = true)
@ConditionalOnMissingBean(OtpProvider.class)
public final class UnavailableOtpProvider implements OtpProvider {
  @Override
  public Delivery send(String mobileNumber, UUID challengeRef, OtpVerifier verifier) {
    throw new AuthenticationException("AUTH_RATE_LIMITED", "Unable to issue an OTP challenge");
  }

  @Override
  public boolean verify(
      String mobileNumber, UUID challengeRef, ProviderReference providerReference, String suppliedOtp) {
    return false;
  }
}
