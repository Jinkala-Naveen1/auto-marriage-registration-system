package com.automarriage.auth;

public final class AuthenticationException extends RuntimeException {
  private final String code;

  public AuthenticationException(String code, String message) {
    super(message);
    this.code = code;
  }

  public String code() {
    return code;
  }
}
