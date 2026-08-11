package com.automarriage.auth;

import java.util.UUID;

public interface OtpProvider {
  Delivery send(String mobileNumber, UUID challengeRef, OtpVerifier verifier);

  boolean verify(
      String mobileNumber, UUID challengeRef, ProviderReference providerReference, String suppliedOtp);

  record Delivery(ProviderReference providerReference, String otpHash) {}

  @FunctionalInterface
  interface OtpVerifier { String hash(String otp); }
}
