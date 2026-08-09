package com.automarriage.submission;

public final class IdempotencyKeyReusedException extends RuntimeException {
  public IdempotencyKeyReusedException() {
    super("Idempotency key was already used for a different request");
  }
}
