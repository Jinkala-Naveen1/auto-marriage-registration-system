package com.automarriage.auth;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

public interface OtpChallengeRepository {
  OtpChallenge create(OtpChallenge challenge);

  Optional<OtpChallenge> createIfAllowed(
      String mobileNumber,
      String requestSourceKey,
      Instant cooldownExclusiveBoundary,
      Instant rateLimitExclusiveBoundary,
      int maximumChallenges,
      Supplier<OtpChallenge> challengeFactory);

  Optional<OtpChallenge> find(UUID id);

  OtpChallenge recordFailure(UUID id, long expectedVersion, int maximumAttempts, Instant at);

  OtpChallenge recordFailureAtomically(UUID id, int maximumAttempts, Instant at);

  OtpChallenge consume(UUID id, long expectedVersion, Instant verifiedAt);

  long countCreatedSince(String mobileNumber, Instant since);
}
