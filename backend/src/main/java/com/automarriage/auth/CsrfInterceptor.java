package com.automarriage.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class CsrfInterceptor implements HandlerInterceptor {
  private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");
  private static final String CSRF_HEADER = "X-CSRF-Token";
  private static final String CSRF_VALIDATED_COOKIE =
      CsrfInterceptor.class.getName() + ".csrfValidatedCookie";

  private final AuthenticationResolver resolver;
  private final SessionRepository sessions;
  private final CredentialHasher hasher;
  private final AuthProperties properties;

  public CsrfInterceptor(
      AuthenticationResolver resolver,
      SessionRepository sessions,
      CredentialHasher hasher,
      AuthProperties properties) {
    this.resolver = resolver;
    this.sessions = sessions;
    this.hasher = hasher;
    this.properties = properties;
  }

  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
      throws Exception {
    if (SAFE_METHODS.contains(request.getMethod()) || isPublicAuthenticationRequest(request)) {
      return true;
    }
    String sessionCredential = AuthenticationResolver.cookieCredential(
        request, properties.sessionCookieName());
    if (sessionCredential == null) {
      return true;
    }
    try {
      resolver.authenticateWithoutTouch(request);
    } catch (AuthenticationException exception) {
      if (!isLogout(request)
          || (!"SESSION_REVOKED".equals(exception.code()) && !"SESSION_EXPIRED".equals(exception.code()))) {
        throw exception;
      }
      return true;
    }
    String csrfHeader = request.getHeader(CSRF_HEADER);
    boolean matchingDoubleSubmit = hasMatchingCsrfValues(request);
    var session = sessions.findByCredentialHash(hasher.hash(sessionCredential)).orElse(null);
    boolean matchesStoredHash = matchingDoubleSubmit && session != null && session.csrfHash() != null
        && hasher.matches(csrfHeader, session.csrfHash());
    if (matchesStoredHash) {
      request.setAttribute(CSRF_VALIDATED_COOKIE, Boolean.TRUE);
      return true;
    }
    reject(response);
    return false;
  }

  @Override
  public void afterCompletion(
      HttpServletRequest request,
      HttpServletResponse response,
      Object handler,
      Exception exception) {
    if (!Boolean.TRUE.equals(request.getAttribute(CSRF_VALIDATED_COOKIE)) || exception != null
        || response.getStatus() < 200 || response.getStatus() >= 400) {
      return;
    }
    try {
      resolver.resolve(request);
    } catch (AuthenticationException ignored) {
      // A concurrent logout or expiry after a successful handler must not replace its response.
    }
  }

  private static void reject(HttpServletResponse response) throws java.io.IOException {
    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.getWriter().write("{\"code\":\"CSRF_VALIDATION_FAILED\","
        + "\"message\":\"CSRF validation failed\",\"errors\":[]}");
  }

  private boolean hasMatchingCsrfValues(HttpServletRequest request) {
    String csrfCookie = AuthenticationResolver.cookieCredential(request, properties.csrfCookieName());
    String csrfHeader = request.getHeader(CSRF_HEADER);
    return csrfCookie != null && csrfHeader != null
        && MessageDigest.isEqual(csrfCookie.getBytes(StandardCharsets.UTF_8),
            csrfHeader.getBytes(StandardCharsets.UTF_8));
  }

  private static boolean isLogout(HttpServletRequest request) {
    return "/api/auth/logout".equals(request.getRequestURI());
  }

  private static boolean isPublicAuthenticationRequest(HttpServletRequest request) {
    if (!"POST".equals(request.getMethod())) {
      return false;
    }
    String path = request.getRequestURI();
    return "/api/auth/otp-challenges".equals(path)
        || path.matches("/api/auth/otp-challenges/[^/]+/verify")
        || "/api/auth/request-otp".equals(path)
        || "/api/auth/verify-otp".equals(path);
  }
}
