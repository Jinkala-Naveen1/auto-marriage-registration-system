package com.automarriage.auth;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class OtpChallengeService {
  private static final String PENDING = "PENDING";
  private static final String LOCKED = "LOCKED";

  private final OtpChallengeRepository repository;
  private final OtpProvider provider;
  private final AuthProperties properties;
  private final CredentialHasher hasher;
  private final Clock clock;

  public OtpChallengeService(
      OtpChallengeRepository repository,
      OtpProvider provider,
      AuthProperties properties,
      CredentialHasher hasher,
      Clock clock) {
    this.repository = repository;
    this.provider = provider;
    this.properties = properties;
    this.hasher = hasher;
    this.clock = clock;
  }

  public ChallengeResponse issue(String mobileNumber, ClientType clientType, RequestSourceKey requestSourceKey) {
    String normalizedMobileNumber = normalize(mobileNumber);
    if (clientType == null || requestSourceKey == null) {
      throw invalidRequest();
    }

    Instant now = clock.instant();
    UUID challengeRef = UUID.randomUUID();
    var challenge = repository.createIfAllowed(
        normalizedMobileNumber,
        requestSourceKey.value(),
        now.minus(properties.resendCooldown()),
        now.minus(properties.challengeTtl()),
        properties.maximumAttempts(),
        () -> newChallenge(challengeRef, normalizedMobileNumber, requestSourceKey.value(), clientType, now))
        .orElseThrow(OtpChallengeService::rateLimited);
    return new ChallengeResponse(challengeRef, mask(normalizedMobileNumber), challenge.expiresAt());
  }

  public VerifiedChallenge verify(UUID challengeRef, String suppliedOtp) {
    if (challengeRef == null || suppliedOtp == null || suppliedOtp.isBlank()) {
      throw invalidRequest();
    }

    Instant now = clock.instant();
    var challenge = repository.find(challengeRef)
        .orElseThrow(() -> new AuthenticationException("OTP_CHALLENGE_NOT_FOUND", "OTP challenge not found"));
    ensureVerifiable(challenge, now);

    boolean providerVerified = provider.verify(
        challenge.mobileNumber(), challengeRef,
        ProviderReference.rehydrate(challenge.providerReference()), suppliedOtp);
    boolean hashVerified = hasher.matches(otpHashValue(challengeRef, suppliedOtp), challenge.otpHash());
    if (!providerVerified || !hashVerified) {
      try {
        var failed = repository.recordFailureAtomically(challenge.id(), properties.maximumAttempts(), now);
        if (LOCKED.equals(failed.state())) {
          throw attemptsExceeded();
        }
      } catch (IllegalStateException exception) {
        throw stateError(challengeRef, now);
      }
      throw new AuthenticationException("INVALID_OTP", "Invalid OTP");
    }

    try {
      repository.consume(challenge.id(), challenge.version(), now);
    } catch (IllegalStateException exception) {
      throw stateError(challengeRef, now);
    }
    return new VerifiedChallenge(challenge.mobileNumber(), challenge.clientType());
  }

  private void ensureVerifiable(OtpChallenge challenge, Instant now) {
    if (!challenge.expiresAt().isAfter(now)) {
      throw new AuthenticationException("OTP_CHALLENGE_EXPIRED", "OTP challenge expired");
    }
    if (LOCKED.equals(challenge.state())) {
      throw attemptsExceeded();
    }
    if (!PENDING.equals(challenge.state())) {
      throw new AuthenticationException("INVALID_OTP", "Invalid OTP");
    }
  }

  private AuthenticationException stateError(UUID challengeRef, Instant now) {
    var current = repository.find(challengeRef)
        .orElseThrow(() -> new AuthenticationException("OTP_CHALLENGE_NOT_FOUND", "OTP challenge not found"));
    if (!current.expiresAt().isAfter(now)) {
      return new AuthenticationException("OTP_CHALLENGE_EXPIRED", "OTP challenge expired");
    }
    if (LOCKED.equals(current.state())) {
      return attemptsExceeded();
    }
    return new AuthenticationException("INVALID_OTP", "Invalid OTP");
  }

  private static String normalize(String mobileNumber) {
    if (mobileNumber == null) {
      throw invalidRequest();
    }
    String compact = mobileNumber.replaceAll("[\\s()-]", "");
    if (compact.startsWith("+91")) {
      compact = compact.substring(3);
    }
    if (!compact.matches("[6-9][0-9]{9}")) {
      throw invalidRequest();
    }
    return compact;
  }

  private static String mask(String mobileNumber) {
    return "******" + mobileNumber.substring(mobileNumber.length() - 4);
  }

  private OtpChallenge newChallenge(
      UUID challengeRef,
      String mobileNumber,
      String requestSourceKey,
      ClientType clientType,
      Instant now) {
    var delivery = provider.send(
        mobileNumber, challengeRef, otp -> hasher.hash(otpHashValue(challengeRef, otp)));
    return new OtpChallenge(
        challengeRef,
        mobileNumber,
        requestSourceKey,
        clientType,
        validOtpHash(delivery.otpHash()),
        delivery.providerReference().value(),
        PENDING,
        0,
        now,
        now.plus(properties.challengeTtl()),
        now,
        null,
        0L);
  }

  private String otpHashValue(UUID challengeRef, String otp) {
    return properties.otpHashPepper() + ":" + challengeRef + ":" + otp;
  }

  private static String validOtpHash(String otpHash) {
    if (otpHash == null || !otpHash.matches("[0-9a-f]{64}")) {
      throw new IllegalStateException("OTP provider did not return a valid OTP verifier");
    }
    return otpHash;
  }

  private static AuthenticationException invalidRequest() {
    return new AuthenticationException("INVALID_AUTH_REQUEST", "Invalid authentication request");
  }

  private static AuthenticationException rateLimited() {
    return new AuthenticationException("AUTH_RATE_LIMITED", "Unable to issue an OTP challenge");
  }

  private static AuthenticationException attemptsExceeded() {
    return new AuthenticationException("OTP_ATTEMPTS_EXCEEDED", "OTP attempts exceeded");
  }
}
