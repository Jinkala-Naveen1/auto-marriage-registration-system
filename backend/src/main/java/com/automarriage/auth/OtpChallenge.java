package com.automarriage.auth;

import java.time.Instant;
import java.util.UUID;

public record OtpChallenge(
    UUID id,
    String mobileNumber,
    String requestSourceKey,
    ClientType clientType,
    String otpHash,
    String providerReference,
    String state,
    int failedAttempts,
    Instant createdAt,
    Instant expiresAt,
    Instant lastSentAt,
    Instant verifiedAt,
    long version) {}
