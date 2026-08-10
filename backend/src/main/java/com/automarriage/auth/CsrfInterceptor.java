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
    if (SAFE_METHODS.contains(request.getMethod())) {
      return true;
    }
    String sessionCredential = AuthenticationResolver.cookieCredential(
        request, properties.sessionCookieName());
    if (sessionCredential == null) {
      return true;
    }
    AuthenticatedPrincipal principal = resolver.resolve(request);
    if (principal.clientType() != ClientType.WEB) {
      return true;
    }
    String csrfCookie = AuthenticationResolver.cookieCredential(request, properties.csrfCookieName());
    String csrfHeader = request.getHeader(CSRF_HEADER);
    boolean matchingDoubleSubmit = csrfCookie != null && csrfHeader != null
        && MessageDigest.isEqual(csrfCookie.getBytes(StandardCharsets.UTF_8),
            csrfHeader.getBytes(StandardCharsets.UTF_8));
    boolean matchesStoredHash = matchingDoubleSubmit && sessions
        .findByCredentialHash(hasher.hash(sessionCredential))
        .map(AuthSession::csrfHash)
        .filter(hash -> hasher.matches(csrfHeader, hash))
        .isPresent();
    if (matchesStoredHash) {
      return true;
    }
    reject(response);
    return false;
  }

  private static void reject(HttpServletResponse response) throws java.io.IOException {
    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.getWriter().write("{\"code\":\"CSRF_VALIDATION_FAILED\","
        + "\"message\":\"CSRF validation failed\",\"errors\":[]}");
  }
}
