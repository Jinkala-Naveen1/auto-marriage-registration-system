package com.automarriage.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;

class AuthenticationResolverTest {
  private final ResolvingAuthenticationService authentication = new ResolvingAuthenticationService();
  private final AuthProperties properties = AuthProperties.defaults();
  private final MockHttpServletRequest request = new MockHttpServletRequest();
  private final AuthenticatedPrincipal principal = new AuthenticatedPrincipal(
      UUID.fromString("e2d2a4f6-4f4f-40e0-99c4-529c3ce4c6ee"), "9876543210", "CITIZEN",
      UUID.fromString("2a4cfb0e-9a6d-4d66-b61f-12ab1d4caefb"), ClientType.MOBILE);
  private AuthenticationResolver resolver;

  @BeforeEach
  void setUp() {
    resolver = new AuthenticationResolver(authentication, properties);
  }

  @Test
  void conflictingBearerAndCookieCredentialsAreRejected() {
    request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer mobile-token");
    request.setCookies(new Cookie(properties.sessionCookieName(), "web-token"));

    assertThatThrownBy(() -> resolver.resolve(request))
        .isInstanceOfSatisfying(AuthenticationException.class,
            error -> assertThat(error.code()).isEqualTo("CONFLICTING_AUTH_CREDENTIALS"));
  }

  @Test
  void matchingBearerAndCookieCredentialsResolveTheSharedCredential() {
    request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer shared-token");
    request.setCookies(new Cookie(properties.sessionCookieName(), "shared-token"));
    authentication.resolveAs("shared-token", principal);

    assertThat(resolver.resolve(request)).isEqualTo(principal);
  }

  @Test
  void cookieCredentialResolvesWhenNoBearerHeaderIsPresent() {
    request.setCookies(new Cookie(properties.sessionCookieName(), "web-token"));
    authentication.resolveAs("web-token", principal);

    assertThat(resolver.resolve(request)).isEqualTo(principal);
  }

  @Test
  void missingOrNonBearerCredentialsAreRejected() {
    request.addHeader(HttpHeaders.AUTHORIZATION, "Basic mobile-token");

    assertThatThrownBy(() -> resolver.resolve(request))
        .isInstanceOfSatisfying(AuthenticationException.class,
            error -> assertThat(error.code()).isEqualTo("AUTHENTICATION_REQUIRED"));
  }

  private static final class ResolvingAuthenticationService extends AuthenticationService {
    private String expectedCredential;
    private AuthenticatedPrincipal principal;

    private ResolvingAuthenticationService() {
      super(null, null, null, null, null, Clock.systemUTC());
    }

    void resolveAs(String credential, AuthenticatedPrincipal resolvedPrincipal) {
      expectedCredential = credential;
      principal = resolvedPrincipal;
    }

    @Override
    public AuthenticatedPrincipal resolve(String credential) {
      return resolveExpectedCredential(credential);
    }

    @Override
    public AuthenticatedPrincipal authenticate(String credential) {
      return resolveExpectedCredential(credential);
    }

    private AuthenticatedPrincipal resolveExpectedCredential(String credential) {
      if (!credential.equals(expectedCredential)) {
        throw new AssertionError("Resolver passed an unexpected credential");
      }
      return principal;
    }
  }
}
