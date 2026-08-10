package com.automarriage.submission;

public final class InvalidIdempotencyKeyException extends RuntimeException {
  public InvalidIdempotencyKeyException() {
    super("Idempotency-Key must contain 8 to 128 permitted ASCII characters");
  }
}
