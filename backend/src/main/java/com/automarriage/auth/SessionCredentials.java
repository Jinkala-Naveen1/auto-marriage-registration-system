package com.automarriage.auth;

public record SessionCredentials(
    ClientType clientType,
    String sessionCredential,
    String csrfCredential,
    AuthenticatedPrincipal principal) {}
