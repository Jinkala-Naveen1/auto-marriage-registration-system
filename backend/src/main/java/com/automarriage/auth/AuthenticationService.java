package com.automarriage.auth;

import com.automarriage.persistence.UserRecord;
import com.automarriage.persistence.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthenticationService {
  private final OtpChallengeService challenges;
  private final UserRepository users;
  private final SessionRepository sessions;
  private final CredentialHasher hasher;
  private final AuthProperties properties;
  private final Clock clock;

  public AuthenticationService(
      OtpChallengeService challenges,
      UserRepository users,
      SessionRepository sessions,
      CredentialHasher hasher,
      AuthProperties properties,
      Clock clock) {
    this.challenges = challenges;
    this.users = users;
    this.sessions = sessions;
    this.hasher = hasher;
    this.properties = properties;
    this.clock = clock;
  }

  @Transactional
  public SessionCredentials verify(UUID challengeRef, String suppliedOtp) {
    var verified = challenges.verify(challengeRef, suppliedOtp);
    var user = users.findOrCreateCitizen(verified.mobileNumber());
    String sessionCredential = hasher.newToken();
    String csrfCredential = verified.clientType() == ClientType.WEB ? hasher.newToken() : null;
    var created = sessions.create(newSession(user, verified.clientType(), sessionCredential, csrfCredential));
    return new SessionCredentials(
        created.clientType(), sessionCredential, csrfCredential, principal(created, user));
  }

  @Transactional
  public AuthenticatedPrincipal resolve(String sessionCredential) {
    Instant now = clock.instant();
    var authenticated = authenticateSession(sessionCredential, now);
    var touched = touchOrReclassify(
        authenticated.session(), authenticated.credentialHash(), now);
    return principal(touched, authenticated.user());
  }

  @Transactional(readOnly = true)
  public AuthenticatedPrincipal authenticate(String sessionCredential) {
    var authenticated = authenticateSession(sessionCredential, clock.instant());
    return principal(authenticated.session(), authenticated.user());
  }

  @Transactional
  public void logout(UUID sessionId) {
    if (sessionId == null) {
      throw required();
    }
    sessions.revoke(sessionId, clock.instant());
  }

  private AuthSession newSession(
      UserRecord user, ClientType clientType, String sessionCredential, String csrfCredential) {
    Instant now = clock.instant();
    Instant absoluteExpiry = now.plus(properties.sessionAbsoluteTtl());
    return new AuthSession(
        UUID.randomUUID(),
        user.id(),
        clientType,
        hasher.hash(sessionCredential),
        csrfCredential == null ? null : hasher.hash(csrfCredential),
        now,
        now,
        nextIdleExpiry(now, absoluteExpiry),
        absoluteExpiry,
        null);
  }

  private Instant nextIdleExpiry(Instant now, Instant absoluteExpiry) {
    Instant proposed = now.plus(properties.sessionIdleTtl());
    return proposed.isAfter(absoluteExpiry) ? absoluteExpiry : proposed;
  }

  private AuthSession touchOrReclassify(AuthSession session, String credentialHash, Instant now) {
    return sessions.touch(session.id(), now, nextIdleExpiry(now, session.absoluteExpiresAt()))
        .orElseGet(() -> reclassify(credentialHash, now));
  }

  private AuthSession reclassify(String credentialHash, Instant now) {
    var current = sessions.findByCredentialHash(credentialHash).orElseThrow(
        AuthenticationService::required);
    ensureActive(current, now);
    return current;
  }

  private static void ensureActive(AuthSession session, Instant now) {
    if (session.revokedAt() != null) {
      throw revoked();
    }
    if (!session.idleExpiresAt().isAfter(now) || !session.absoluteExpiresAt().isAfter(now)) {
      throw expired();
    }
  }

  private static AuthenticatedPrincipal principal(AuthSession session, UserRecord user) {
    return new AuthenticatedPrincipal(
        user.id(), user.mobileNumber(), user.role(), session.id(), session.clientType());
  }

  private static AuthenticationException required() {
    return new AuthenticationException("AUTHENTICATION_REQUIRED", "Authentication required");
  }

  private static AuthenticationException expired() {
    return new AuthenticationException("SESSION_EXPIRED", "Session expired");
  }

  private static AuthenticationException revoked() {
    return new AuthenticationException("SESSION_REVOKED", "Session revoked");
  }

  private AuthenticatedSession authenticateSession(String sessionCredential, Instant now) {
    if (sessionCredential == null || sessionCredential.isBlank()) {
      throw required();
    }
    String credentialHash = hasher.hash(sessionCredential);
    var session = sessions.findByCredentialHash(credentialHash).orElseThrow(
        AuthenticationService::required);
    if (!hasher.matches(sessionCredential, session.credentialHash())) {
      throw required();
    }
    ensureActive(session, now);
    var user = users.findById(session.userId()).orElseThrow(AuthenticationService::required);
    return new AuthenticatedSession(session, credentialHash, user);
  }

  private record AuthenticatedSession(AuthSession session, String credentialHash, UserRecord user) {}
}
