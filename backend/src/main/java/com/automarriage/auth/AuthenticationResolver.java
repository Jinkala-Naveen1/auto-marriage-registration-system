package com.automarriage.auth;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;

@Component
public class AuthenticationResolver {
  private final AuthenticationService authentication;
  private final AuthProperties properties;

  public AuthenticationResolver(AuthenticationService authentication, AuthProperties properties) {
    this.authentication = authentication;
    this.properties = properties;
  }

  public AuthenticatedPrincipal resolve(HttpServletRequest request) {
    return authentication.resolve(credential(request));
  }

  public AuthenticatedPrincipal authenticateWithoutTouch(HttpServletRequest request) {
    return authentication.authenticate(credential(request));
  }

  private String credential(HttpServletRequest request) {
    String bearer = bearerCredential(request.getHeader(HttpHeaders.AUTHORIZATION));
    String cookie = cookieCredential(request, properties.sessionCookieName());
    if (bearer != null && cookie != null && !bearer.equals(cookie)) {
      throw new AuthenticationException("CONFLICTING_AUTH_CREDENTIALS", "Conflicting credentials");
    }
    String credential = bearer != null ? bearer : cookie;
    if (credential == null) {
      throw new AuthenticationException("AUTHENTICATION_REQUIRED", "Authentication required");
    }
    return credential;
  }

  static String bearerCredential(String authorization) {
    if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
      return null;
    }
    String credential = authorization.substring(7).trim();
    return credential.isEmpty() || credential.indexOf(' ') >= 0 ? null : credential;
  }

  static String cookieCredential(HttpServletRequest request, String cookieName) {
    Cookie[] cookies = request.getCookies();
    if (cookies == null) {
      return null;
    }
    for (Cookie cookie : cookies) {
      if (cookieName.equals(cookie.getName()) && cookie.getValue() != null
          && !cookie.getValue().isBlank()) {
        return cookie.getValue();
      }
    }
    return null;
  }
}
