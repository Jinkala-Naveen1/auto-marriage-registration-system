package com.automarriage.auth;

import java.util.UUID;

public interface OtpProvider {
  Delivery send(String mobileNumber, UUID challengeRef);

  boolean verify(String mobileNumber, UUID challengeRef, String providerReference, String suppliedOtp);

  record Delivery(String providerReference) {}
}
