# Secure Authentication and Sessions Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace process-local bearer tokens with durable PostgreSQL-backed OTP challenges and revocable dual-mode web/mobile sessions.

**Architecture:** Focused authentication services own challenge and session policy behind repository and provider ports. One durable session model issues HttpOnly-cookie credentials to web clients and opaque bearer credentials to mobile clients; an HTTP resolver converts either transport into one authenticated principal, while CSRF applies only to cookie-authenticated unsafe requests.

**Tech Stack:** Java 21, Spring Boot 3.5.3, Spring MVC, Jakarta Validation, Spring JDBC, PostgreSQL 17, Flyway, Jackson, springdoc-openapi 2.8.17, Testcontainers, JUnit 5, AssertJ, MockMvc.

## Global Constraints

- Preserve existing user and application UUIDs; deployment may invalidate only process-local prototype tokens.
- Canonical endpoints are `/api/auth/otp-challenges`, `/api/auth/otp-challenges/{challengeRef}/verify`, `/api/auth/session`, and `/api/auth/logout`.
- Keep `/api/auth/request-otp`, `/api/auth/verify-otp`, and `/api/me` as deprecated mobile compatibility adapters for the current Flutter prototype.
- OTP lifetime is 5 minutes, maximum attempts is 5, resend cooldown is 30 seconds, session idle lifetime is 30 minutes, and absolute lifetime is 12 hours.
- Store only credential, CSRF, and OTP hashes; never persist or log raw OTPs, session credentials, or CSRF values.
- Web credentials use HttpOnly, SameSite=Lax cookies and CSRF validation; mobile credentials use an opaque bearer token.
- Secure cookies are mandatory outside explicit local/test profiles; the development OTP provider is forbidden in production.
- PostgreSQL 17 is authoritative for multi-instance challenge, rate-limit, session, expiry, and revocation behavior.
- Every production change follows red/green/refactor, and every integration test uses the existing PostgreSQL Testcontainers harness.
- Unknown JSON fields and internal authentication persistence types remain unavailable to clients.

---

## File Structure

- `auth/AuthProperties.java`: validated durations, limits, cookie names, and environment switches.
- `auth/ClientType.java`: closed `WEB` / `MOBILE` client enum.
- `auth/AuthenticatedPrincipal.java`: transport-independent authenticated identity.
- `auth/CredentialHasher.java`: SHA-256 hashing, constant-time comparison, and secure token generation.
- `auth/OtpProvider.java`: replaceable delivery/verification boundary.
- `auth/DevelopmentOtpProvider.java`: local/test OTP `123456` adapter.
- `auth/OtpChallenge.java`, `auth/AuthSession.java`: immutable domain/persistence values.
- `auth/OtpChallengeRepository.java`, `auth/SessionRepository.java`: persistence ports.
- `auth/JdbcOtpChallengeRepository.java`, `auth/JdbcSessionRepository.java`: PostgreSQL adapters.
- `auth/AuthenticationService.java`: challenge, verification, session resolution, and logout policy.
- `auth/AuthenticationException.java`: stable code-bearing domain failure.
- `auth/AuthenticationController.java`: canonical and deprecated compatibility HTTP APIs.
- `auth/AuthenticationResolver.java`: bearer/cookie credential extraction and principal resolution.
- `auth/CsrfInterceptor.java`, `auth/AuthWebConfiguration.java`: cookie-authenticated mutation protection.
- `db/migration/V3__add_authentication_sessions.sql`: durable challenge/session schema.
- `Store.java`, `ApiController.java`: remove process-local tokens and consume authenticated principals.

---

### Task 1: Authentication Policy and Cryptographic Primitives

**Files:**
- Create: `backend/src/main/java/com/automarriage/auth/AuthProperties.java`
- Create: `backend/src/main/java/com/automarriage/auth/ClientType.java`
- Create: `backend/src/main/java/com/automarriage/auth/AuthenticatedPrincipal.java`
- Create: `backend/src/main/java/com/automarriage/auth/CredentialHasher.java`
- Modify: `backend/src/main/java/com/automarriage/Application.java`
- Modify: `backend/src/main/resources/application.yml`
- Modify: `backend/src/test/resources/application.yml`
- Modify: `docker-compose.yml`
- Test: `backend/src/test/java/com/automarriage/auth/CredentialHasherTest.java`
- Test: `backend/src/test/java/com/automarriage/auth/AuthPropertiesTest.java`

**Interfaces:**
- Produces: `AuthProperties`, `ClientType`, `AuthenticatedPrincipal`, `CredentialHasher.hash(String)`, `CredentialHasher.matches(String,String)`, and `CredentialHasher.newToken()`.
- Consumes: Java `Clock`, `SecureRandom`, `MessageDigest`, and Spring configuration properties.

- [ ] **Step 1: Write failing primitive and property tests**

```java
@Test
void hashesCredentialsWithoutRetainingRawValuesAndComparesInConstantTimeBoundary() {
  var hasher = new CredentialHasher(new SecureRandom(new byte[] {1, 2, 3}));
  var raw = hasher.newToken();
  var hash = hasher.hash(raw);
  assertThat(raw).isNotBlank().doesNotContain(hash);
  assertThat(hash).matches("[0-9a-f]{64}");
  assertThat(hasher.matches(raw, hash)).isTrue();
  assertThat(hasher.matches(raw + "x", hash)).isFalse();
}

@Test
void defaultsMatchTheApprovedAuthenticationPolicy() {
  var properties = AuthProperties.defaults();
  assertThat(properties.challengeTtl()).isEqualTo(Duration.ofMinutes(5));
  assertThat(properties.maximumAttempts()).isEqualTo(5);
  assertThat(properties.resendCooldown()).isEqualTo(Duration.ofSeconds(30));
  assertThat(properties.sessionIdleTtl()).isEqualTo(Duration.ofMinutes(30));
  assertThat(properties.sessionAbsoluteTtl()).isEqualTo(Duration.ofHours(12));
}
```

- [ ] **Step 2: Run tests and verify RED**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=CredentialHasherTest,AuthPropertiesTest' test`

Expected: compilation fails because the `auth` primitives do not exist.

- [ ] **Step 3: Implement the minimal primitives and validated configuration**

```java
@ConfigurationProperties("app.auth")
@Validated
public record AuthProperties(
    @NotNull Duration challengeTtl,
    @Min(1) int maximumAttempts,
    @NotNull Duration resendCooldown,
    @NotNull Duration sessionIdleTtl,
    @NotNull Duration sessionAbsoluteTtl,
    @NotBlank String sessionCookieName,
    @NotBlank String csrfCookieName,
    boolean secureCookies,
    boolean developmentOtpEnabled) {
  public static AuthProperties defaults() {
    return new AuthProperties(Duration.ofMinutes(5), 5, Duration.ofSeconds(30),
        Duration.ofMinutes(30), Duration.ofHours(12), "AMRS_SESSION", "AMRS_CSRF", true, false);
  }
}

public enum ClientType { WEB, MOBILE }

public record AuthenticatedPrincipal(
    UUID userId, String mobileNumber, String role, UUID sessionId, ClientType clientType) {}
```

`CredentialHasher.newToken()` generates 32 random bytes and Base64 URL-encodes without
padding. `matches` hashes the raw value and calls `MessageDigest.isEqual` on UTF-8 bytes.
Enable `@ConfigurationPropertiesScan` on `Application`. Production defaults set
`secure-cookies: true` and `development-otp-enabled: false`; the existing test resource sets
`secure-cookies: false` and `development-otp-enabled: true`. Local Compose supplies the same
two development overrides through environment variables rather than weakening defaults.

- [ ] **Step 4: Run focused tests and commit**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=CredentialHasherTest,AuthPropertiesTest' test`

Expected: all primitive and configuration tests pass.

```powershell
git add backend/src/main/java/com/automarriage/Application.java backend/src/main/java/com/automarriage/auth backend/src/main/resources/application.yml backend/src/test/resources/application.yml backend/src/test/java/com/automarriage/auth docker-compose.yml
git commit -m "feat: define authentication security policy"
```

---

### Task 2: Durable Challenge and Session Repositories

**Files:**
- Create: `backend/src/main/resources/db/migration/V3__add_authentication_sessions.sql`
- Create: `backend/src/main/java/com/automarriage/auth/OtpChallenge.java`
- Create: `backend/src/main/java/com/automarriage/auth/AuthSession.java`
- Create: `backend/src/main/java/com/automarriage/auth/OtpChallengeRepository.java`
- Create: `backend/src/main/java/com/automarriage/auth/SessionRepository.java`
- Create: `backend/src/main/java/com/automarriage/auth/JdbcOtpChallengeRepository.java`
- Create: `backend/src/main/java/com/automarriage/auth/JdbcSessionRepository.java`
- Modify: `backend/src/test/java/com/automarriage/PostgresIntegrationTest.java`
- Test: `backend/src/test/java/com/automarriage/auth/JdbcOtpChallengeRepositoryTest.java`
- Test: `backend/src/test/java/com/automarriage/auth/JdbcSessionRepositoryTest.java`

**Interfaces:**
- Produces: challenge create/find/fail/consume operations and session create/find/touch/revoke operations.
- Consumes: `ClientType`, UUIDs, hashes, `Instant`, `JdbcTemplate`, and existing `users` rows.

- [ ] **Step 1: Add migration and failing repository round-trip tests**

```sql
create table otp_challenges (
  id uuid primary key,
  mobile_number varchar(10) not null,
  client_type varchar(16) not null check (client_type in ('WEB','MOBILE')),
  otp_hash varchar(64) not null,
  provider_reference varchar(128),
  state varchar(16) not null check (state in ('PENDING','VERIFIED','LOCKED','REVOKED')),
  failed_attempts integer not null default 0,
  created_at timestamptz not null,
  expires_at timestamptz not null,
  last_sent_at timestamptz not null,
  verified_at timestamptz,
  version bigint not null default 0
);

create table auth_sessions (
  id uuid primary key,
  user_id uuid not null references users(id),
  client_type varchar(16) not null check (client_type in ('WEB','MOBILE')),
  credential_hash varchar(64) not null unique,
  csrf_hash varchar(64),
  created_at timestamptz not null,
  last_used_at timestamptz not null,
  idle_expires_at timestamptz not null,
  absolute_expires_at timestamptz not null,
  revoked_at timestamptz,
  check ((client_type='WEB' and csrf_hash is not null) or (client_type='MOBILE' and csrf_hash is null))
);
```

Repository tests must prove round trips, strict compare-and-set consumption, attempt locking
at five failures, credential-hash lookup, touch bounded by absolute expiry, and revocation.

- [ ] **Step 2: Run tests and verify RED**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=JdbcOtpChallengeRepositoryTest,JdbcSessionRepositoryTest,PostgresIntegrationTestSmokeTest' test`

Expected: compilation or migration assertions fail because the repositories and V3 schema do not exist.

- [ ] **Step 3: Implement JDBC repositories with strict predicates**

```java
public interface OtpChallengeRepository {
  OtpChallenge create(OtpChallenge challenge);
  Optional<OtpChallenge> find(UUID id);
  OtpChallenge recordFailure(UUID id, long expectedVersion, int maximumAttempts, Instant at);
  OtpChallenge consume(UUID id, long expectedVersion, Instant verifiedAt);
  long countCreatedSince(String mobileNumber, Instant since);
}

public interface SessionRepository {
  AuthSession create(AuthSession session);
  Optional<AuthSession> findByCredentialHash(String credentialHash);
  AuthSession touch(UUID id, Instant lastUsedAt, Instant idleExpiresAt);
  boolean revoke(UUID id, Instant revokedAt);
}
```

Every update predicates on ID, expected state/version, and applicable expiry boundary. Extend
the Flyway smoke test from five to seven domain tables.

- [ ] **Step 4: Run repository tests and commit**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=JdbcOtpChallengeRepositoryTest,JdbcSessionRepositoryTest,PostgresIntegrationTestSmokeTest' test`

```powershell
git add backend/src/main/resources/db/migration backend/src/main/java/com/automarriage/auth backend/src/test/java/com/automarriage/auth backend/src/test/java/com/automarriage/PostgresIntegrationTest.java
git commit -m "feat: persist authentication challenges and sessions"
```

---

### Task 3: OTP Challenge Policy and Provider Boundary

**Files:**
- Create: `backend/src/main/java/com/automarriage/auth/OtpProvider.java`
- Create: `backend/src/main/java/com/automarriage/auth/DevelopmentOtpProvider.java`
- Create: `backend/src/main/java/com/automarriage/auth/AuthenticationException.java`
- Create: `backend/src/main/java/com/automarriage/auth/OtpChallengeService.java`
- Test: `backend/src/test/java/com/automarriage/auth/OtpChallengeServiceTest.java`

**Interfaces:**
- Produces: `ChallengeResponse issue(String,ClientType,String)` and `VerifiedChallenge verify(UUID,String)`.
- Consumes: challenge repository, provider, properties, hasher, clock, normalized mobile number, and request-source key.

- [ ] **Step 1: Write failing policy tests**

```java
@Test
void challengeIsMaskedHasFiveMinuteExpiryAndStoresOnlyTheOtpHash() {
  var response = service.issue("9876543210", ClientType.WEB, "source-a");
  assertThat(response.maskedDestination()).isEqualTo("******3210");
  assertThat(response.expiresAt()).isEqualTo(now.plus(Duration.ofMinutes(5)));
  assertThat(repository.find(response.challengeRef()).orElseThrow().otpHash())
      .matches("[0-9a-f]{64}").doesNotContain("123456");
}

@Test
void fifthInvalidAttemptLocksChallengeAndSuccessCannotBeReplayed() {
  var challenge = service.issue("9876543211", ClientType.MOBILE, "source-b");
  for (int attempt = 1; attempt < 5; attempt++) {
    assertThatThrownBy(() -> service.verify(challenge.challengeRef(), "111111"))
        .isInstanceOfSatisfying(AuthenticationException.class,
            error -> assertThat(error.code()).isEqualTo("INVALID_OTP"));
  }
  assertThatThrownBy(() -> service.verify(challenge.challengeRef(), "111111"))
      .isInstanceOfSatisfying(AuthenticationException.class,
          error -> assertThat(error.code()).isEqualTo("OTP_ATTEMPTS_EXCEEDED"));
}
```

Add exact boundary tests for expiry, 30-second resend cooldown, database-backed rate limit,
mobile-number normalization, and response indistinguishability.

- [ ] **Step 2: Run tests and verify RED**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=OtpChallengeServiceTest' test`

Expected: compilation fails because challenge policy types do not exist.

- [ ] **Step 3: Implement minimal challenge policy**

```java
public interface OtpProvider {
  Delivery send(String mobileNumber, UUID challengeRef);
  boolean verify(String mobileNumber, UUID challengeRef, String suppliedOtp);
  record Delivery(String providerReference) {}
}

public record ChallengeResponse(UUID challengeRef, String maskedDestination, Instant expiresAt) {}
public record VerifiedChallenge(String mobileNumber, ClientType clientType) {}

public final class AuthenticationException extends RuntimeException {
  private final String code;
  public AuthenticationException(String code, String message) { super(message); this.code = code; }
  public String code() { return code; }
}
```

Issue stores a challenge-scoped OTP hash, rejects cooldown/rate excess with
`AUTH_RATE_LIMITED`, and never signals whether a user exists. Verify checks state and expiry,
uses constant-time comparison, records each failure atomically, and consumes success once.

- [ ] **Step 4: Run tests and commit**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=OtpChallengeServiceTest,JdbcOtpChallengeRepositoryTest' test`

```powershell
git add backend/src/main/java/com/automarriage/auth backend/src/test/java/com/automarriage/auth
git commit -m "feat: enforce OTP challenge policy"
```

---

### Task 4: Durable Session Creation, Resolution, Expiry, and Logout

**Files:**
- Create: `backend/src/main/java/com/automarriage/auth/SessionCredentials.java`
- Create: `backend/src/main/java/com/automarriage/auth/AuthenticationService.java`
- Test: `backend/src/test/java/com/automarriage/auth/AuthenticationServiceTest.java`
- Test: `backend/src/test/java/com/automarriage/auth/AuthenticationConcurrencyTest.java`

**Interfaces:**
- Produces: `SessionCredentials verify(...)`, `AuthenticatedPrincipal resolve(String)`, and `void logout(UUID)`.
- Consumes: verified challenges, user repository, session repository, hasher, properties, and clock.

- [ ] **Step 1: Write failing web/mobile session tests**

```java
@Test
void webVerificationCreatesCookieAndCsrfCredentialsButMobileCreatesBearerOnly() {
  var web = service.verify(webChallenge, "123456");
  assertThat(web.clientType()).isEqualTo(ClientType.WEB);
  assertThat(web.sessionCredential()).isNotBlank();
  assertThat(web.csrfCredential()).isNotBlank();

  var mobile = service.verify(mobileChallenge, "123456");
  assertThat(mobile.clientType()).isEqualTo(ClientType.MOBILE);
  assertThat(mobile.sessionCredential()).isNotBlank();
  assertThat(mobile.csrfCredential()).isNull();
}

@Test
void idleExpirySlidesButNeverPastAbsoluteExpiryAndLogoutRevokesImmediately() {
  var issued = service.verify(mobileChallenge, "123456");
  clock.advance(Duration.ofMinutes(29));
  var principal = service.resolve(issued.sessionCredential());
  assertThat(principal.userId()).isEqualTo(owner.id());
  service.logout(principal.sessionId());
  assertThatThrownBy(() -> service.resolve(issued.sessionCredential()))
      .isInstanceOfSatisfying(AuthenticationException.class,
          error -> assertThat(error.code()).isEqualTo("SESSION_REVOKED"));
}
```

Add a two-thread PostgreSQL test proving concurrent verification of one challenge creates one
session and returns one success plus one consumed-challenge failure.

- [ ] **Step 2: Run tests and verify RED**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=AuthenticationServiceTest,AuthenticationConcurrencyTest' test`

- [ ] **Step 3: Implement session orchestration**

```java
public record SessionCredentials(
    ClientType clientType,
    String sessionCredential,
    String csrfCredential,
    AuthenticatedPrincipal principal) {}

@Transactional
public SessionCredentials verify(UUID challengeRef, String suppliedOtp) {
  var verified = challenges.verify(challengeRef, suppliedOtp);
  var user = users.findOrCreateCitizen(verified.mobileNumber());
  var raw = hasher.newToken();
  var csrf = verified.clientType() == ClientType.WEB ? hasher.newToken() : null;
  var created = sessions.create(session(user, verified.clientType(), raw, csrf));
  return credentials(created, raw, csrf, user);
}
```

Resolution rejects revoked, idle-expired, and absolute-expired sessions with distinct stable
codes, then updates `last_used_at` and idle expiry without exceeding absolute expiry.

- [ ] **Step 4: Run focused tests and commit**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=AuthenticationServiceTest,AuthenticationConcurrencyTest,JdbcSessionRepositoryTest' test`

```powershell
git add backend/src/main/java/com/automarriage/auth backend/src/test/java/com/automarriage/auth
git commit -m "feat: create durable revocable sessions"
```

---

### Task 5: HTTP Credential Resolution and CSRF Enforcement

**Files:**
- Create: `backend/src/main/java/com/automarriage/auth/AuthenticationResolver.java`
- Create: `backend/src/main/java/com/automarriage/auth/CsrfInterceptor.java`
- Create: `backend/src/main/java/com/automarriage/auth/AuthWebConfiguration.java`
- Test: `backend/src/test/java/com/automarriage/auth/AuthenticationResolverTest.java`
- Test: `backend/src/test/java/com/automarriage/auth/CsrfApiTest.java`

**Interfaces:**
- Produces: `AuthenticatedPrincipal resolve(HttpServletRequest)` and Spring MVC CSRF interception.
- Consumes: Authorization header, session cookie, CSRF cookie/header, request method, and `AuthenticationService`.

- [ ] **Step 1: Write failing resolver and CSRF tests**

```java
@Test
void conflictingBearerAndCookieCredentialsAreRejected() {
  request.addHeader(AUTHORIZATION, "Bearer mobile-token");
  request.setCookies(new Cookie("AMRS_SESSION", "web-token"));
  assertThatThrownBy(() -> resolver.resolve(request))
      .isInstanceOfSatisfying(AuthenticationException.class,
          error -> assertThat(error.code()).isEqualTo("CONFLICTING_AUTH_CREDENTIALS"));
}

@Test
void cookieMutationRequiresMatchingCsrfCookieAndHeader() throws Exception {
  mockMvc.perform(post("/api/auth/logout").cookie(sessionCookie))
      .andExpect(status().isForbidden())
      .andExpect(jsonPath("$.code").value("CSRF_VALIDATION_FAILED"));
}
```

Also prove safe methods need no CSRF, bearer-only unsafe requests bypass browser CSRF, and
matching cookie/header values succeed.

- [ ] **Step 2: Run tests and verify RED**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=AuthenticationResolverTest,CsrfApiTest' test`

- [ ] **Step 3: Implement resolver and interceptor**

```java
public AuthenticatedPrincipal resolve(HttpServletRequest request) {
  var bearer = bearerCredential(request.getHeader(HttpHeaders.AUTHORIZATION));
  var cookie = cookieCredential(request, properties.sessionCookieName());
  if (bearer != null && cookie != null && !bearer.equals(cookie)) {
    throw new AuthenticationException("CONFLICTING_AUTH_CREDENTIALS", "Conflicting credentials");
  }
  var raw = bearer != null ? bearer : cookie;
  if (raw == null) throw new AuthenticationException("AUTHENTICATION_REQUIRED", "Authentication required");
  return authentication.resolve(raw);
}
```

The interceptor applies only to unsafe methods authenticated by the web cookie and compares
the CSRF header against both the CSRF cookie and stored hash using constant-time comparison.

- [ ] **Step 4: Run focused tests and commit**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=AuthenticationResolverTest,CsrfApiTest' test`

```powershell
git add backend/src/main/java/com/automarriage/auth backend/src/test/java/com/automarriage/auth
git commit -m "feat: enforce session transport security"
```

---

### Task 6: Canonical Authentication API and Mobile Compatibility

**Files:**
- Create: `backend/src/main/java/com/automarriage/auth/AuthenticationController.java`
- Create: `backend/src/main/java/com/automarriage/auth/AuthApiModels.java`
- Modify: `backend/src/main/java/com/automarriage/api/ApiExceptionHandler.java`
- Modify: `backend/src/main/java/com/automarriage/ApiController.java`
- Modify: `backend/src/main/java/com/automarriage/Store.java`
- Modify: `backend/src/test/java/com/automarriage/AuthApiTest.java`
- Test: `backend/src/test/java/com/automarriage/auth/WebAuthenticationApiTest.java`
- Test: `backend/src/test/java/com/automarriage/auth/MobileAuthenticationApiTest.java`

**Interfaces:**
- Produces: canonical challenge/verify/session/logout endpoints plus deprecated compatibility adapters.
- Consumes: authentication service, resolver, credential hasher, `ResponseCookie`, stable exception handler, and existing protected APIs.

- [ ] **Step 1: Write failing canonical and compatibility API tests**

```java
@Test
void webVerificationSetsSecureHttpOnlySessionAndReadableCsrfCookiesWithoutJsonCredential() {
  var challenge = issue("9876543210", "WEB");
  var response = verify(challenge, "123456");
  assertThat(response.getHeaders().get(HttpHeaders.SET_COOKIE))
      .anyMatch(value -> value.contains("AMRS_SESSION=") && value.contains("HttpOnly")
          && value.contains("SameSite=Lax"));
  assertThat(response.getBody()).doesNotContainKeys("token", "sessionCredential", "csrfCredential");
}

@Test
void deprecatedMobileVerifyReturnsBearerBackedByDurableSession() {
  var response = http.postForEntity(url("/api/auth/verify-otp"),
      Map.of("mobileNumber", "9876543211", "otp", "123456"), Map.class);
  assertThat(response.getBody()).containsKeys("token").containsEntry("role", "CITIZEN");
}
```

Add logout cookie clearing, idempotent logout, stable error mapping, deprecated OpenAPI flags,
and protected application access through both transports.

- [ ] **Step 2: Run tests and verify RED**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=WebAuthenticationApiTest,MobileAuthenticationApiTest,AuthApiTest' test`

- [ ] **Step 3: Implement controllers and remove the token map**

```java
@PostMapping("/otp-challenges")
ChallengeResponse issue(@Valid @RequestBody ChallengeRequest request,
    HttpServletRequest servletRequest) {
  return authentication.issue(
      request.mobileNumber(), request.clientType(), requestSourceKey(servletRequest));
}

@PostMapping("/otp-challenges/{challengeRef}/verify")
ResponseEntity<SessionResponse> verify(@PathVariable UUID challengeRef,
    @Valid @RequestBody VerifyRequest request) {
  return verificationResponse(authentication.verify(challengeRef, request.otp()));
}

private String requestSourceKey(HttpServletRequest request) {
  return hasher.hash(request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr());
}
```

`AuthApiModels` defines `ChallengeRequest(String mobileNumber, ClientType clientType)`,
`VerifyRequest(String otp)`, `SessionResponse(UUID userId,String mobileNumber,String role,
ClientType clientType,String token)`, and the canonical challenge response. The private
`verificationResponse(SessionCredentials)` method sets `ResponseCookie` headers for `WEB`,
returns the bearer token only for `MOBILE`, and always returns the same safe principal fields.

Remove `Store.tokens`, `Store.login`, and bearer parsing from `Store`. Change protected
controller methods to accept `HttpServletRequest` and resolve the principal once through
`AuthenticationResolver`, then map it to the existing `Store.User` domain projection.
Compatibility verify internally issues and consumes a `MOBILE` challenge through the same
services; it must not create a second authentication implementation.

- [ ] **Step 4: Run API and application regressions and commit**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=WebAuthenticationApiTest,MobileAuthenticationApiTest,AuthApiTest,EndToEndApiTest,ApplicationDraftApiTest,SubmissionApiTest' test`

```powershell
git add backend/src/main/java/com/automarriage backend/src/test/java/com/automarriage
git commit -m "feat: expose durable dual-mode authentication"
```

---

### Task 7: Restart, Multi-Context, OpenAPI, and Credential-Leak Evidence

**Files:**
- Modify: `backend/src/test/java/com/automarriage/PersistenceRestartTest.java`
- Modify: `backend/src/test/java/com/automarriage/ApplicationOpenApiTest.java`
- Create: `backend/src/test/java/com/automarriage/auth/AuthenticationPersistenceTest.java`
- Create: `backend/src/test/java/com/automarriage/auth/AuthenticationSecurityTest.java`

**Interfaces:**
- Produces: executable delivery evidence for restart durability, multi-instance resolution, credential secrecy, and OpenAPI.
- Consumes: two Spring contexts sharing the PostgreSQL container, JDBC inspection, canonical endpoints, and generated `/v3/api-docs`.

- [ ] **Step 1: Write failing restart and secrecy tests**

```java
@Test
void mobileSessionCreatedInOneContextResolvesAfterRestartInAnotherContext() {
  String token;
  try (var first = startContext()) { token = mobileLogin(first, "9876543212"); }
  try (var second = startContext()) {
    assertThat(resolveSession(second, token).mobileNumber()).isEqualTo("9876543212");
  }
}

@Test
void databaseAndErrorsNeverContainIssuedCredentialsOrOtp() {
  var issued = mobileLoginThroughApi("9876543213");
  assertThat(jdbc.queryForObject("select credential_hash from auth_sessions limit 1", String.class))
      .doesNotContain(issued.token()).matches("[0-9a-f]{64}");
  assertThat(jdbc.queryForObject("select otp_hash from otp_challenges limit 1", String.class))
      .doesNotContain("123456");
}
```

OpenAPI assertions cover canonical schemas, cookie/header security descriptions, stable
errors, deprecated compatibility operations, and absence of persistence records/hashes.

- [ ] **Step 2: Run tests and verify RED**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=AuthenticationPersistenceTest,AuthenticationSecurityTest,PersistenceRestartTest,ApplicationOpenApiTest' test`

- [ ] **Step 3: Add only missing production annotations or mappings revealed by tests**

Use `@Operation(deprecated = true)` on compatibility operations and explicit `@ApiResponse`
schemas for authentication failures. Do not expose `AuthSession`, `OtpChallenge`, or hashes
as controller return types.

- [ ] **Step 4: Run focused evidence and commit**

Run: `.\backend\mvnw.cmd -f backend\pom.xml '-Dtest=AuthenticationPersistenceTest,AuthenticationSecurityTest,PersistenceRestartTest,ApplicationOpenApiTest' test`

```powershell
git add backend/src/main/java/com/automarriage backend/src/test/java/com/automarriage
git commit -m "test: verify durable authentication security"
```

---

### Task 8: Delivery Synchronization and Full Verification

**Files:**
- Modify: `README.md`
- Modify: `docs/context.md`
- Modify: `docs/implementation/gaps.md`
- Create: `specs/dev-005-secure-auth-sessions/context.md`
- Create: `specs/dev-005-secure-auth-sessions/test-plan-dev.md`

**Interfaces:**
- Produces: synchronized operator instructions, gap closure evidence, and production-type-to-test traceability.
- Consumes: final verified test count, canonical OpenAPI paths, cookie/bearer behavior, and retained non-goals.

- [ ] **Step 1: Run full verification**

Run: `.\backend\mvnw.cmd -f backend\pom.xml test`

Expected: zero failures and zero errors across all PostgreSQL 17 tests.

Run: `docker compose config --quiet`

Expected: exit 0.

- [ ] **Step 2: Synchronize documentation and gap register**

Document challenge/session endpoints, web cookie and CSRF use, mobile bearer use, expiry
defaults, logout, development-provider restrictions, and migration logout. Resolve GAP-002
only with restart/revocation evidence. Narrow GAP-003 to the retained local provider and keep
GAP-004 open until an approved production provider is integrated. Do not close GAP-018;
frontend convergence remains DEV-006.

Create `test-plan-dev.md` mapping every production authentication type to focused tests and
record the exact full-suite count from Step 1.

- [ ] **Step 3: Verify documentation and diff**

Run: `rg -n -i "TBD|TODO|FIXME" README.md docs/context.md docs/implementation/gaps.md specs/dev-005-secure-auth-sessions`

Expected: no DEV-005 placeholders.

Run: `git diff --check`

Expected: exit 0.

- [ ] **Step 4: Commit delivery evidence**

```powershell
git add README.md docs/context.md docs/implementation/gaps.md specs/dev-005-secure-auth-sessions
git commit -m "docs: synchronize secure authentication delivery"
```

---

## Final Review Checklist

- Raw OTP, session, and CSRF values are absent from PostgreSQL and logs.
- Web verification sets HttpOnly SameSite=Lax session cookie and a separate CSRF cookie.
- Production configuration cannot enable insecure cookies or the development OTP provider.
- Mobile verification returns one opaque bearer value backed by the shared session table.
- Cookie and bearer transports resolve to the same principal and conflicting credentials fail.
- Unsafe cookie-authenticated requests require matching CSRF cookie/header/stored hash.
- Challenge expiry, cooldown, attempts, rate limiting, consumption, and concurrency are tested.
- Idle expiry slides without exceeding the 12-hour absolute expiry.
- Logout and revocation take effect immediately and survive restart.
- Two Spring contexts can resolve the same durable session.
- Legacy Flutter endpoints remain deprecated adapters rather than parallel authentication code.
- Existing application authorization, submission, registrar, and certificate regressions pass.
- OpenAPI exposes canonical contracts and stable errors without persistence models.
- GAP-002 is closed only with executable durability/revocation evidence; GAP-003, GAP-004, and GAP-018 remain accurately scoped.
