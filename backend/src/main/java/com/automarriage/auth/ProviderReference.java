package com.automarriage.auth;

/** Opaque provider-owned correlation material; never an OTP value. */
public final class ProviderReference {
  private final String value;

  private ProviderReference(String value) {
    if (value == null || value.isBlank() || value.matches("\\d{6}")) {
      throw new IllegalArgumentException("Provider reference must not be a raw OTP");
    }
    this.value = value;
  }

  public static ProviderReference fromProvider(String value) {
    return new ProviderReference(value);
  }

  static ProviderReference rehydrate(String value) {
    return new ProviderReference(value);
  }

  public String value() {
    return value;
  }
}
