package com.automarriage.auth;

import java.time.Instant;
import java.util.UUID;

public record ChallengeResponse(UUID challengeRef, String maskedDestination, Instant expiresAt) {}
