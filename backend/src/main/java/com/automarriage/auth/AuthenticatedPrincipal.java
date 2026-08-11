package com.automarriage.auth;

import java.util.UUID;

public record AuthenticatedPrincipal(
    UUID userId, String mobileNumber, String role, UUID sessionId, ClientType clientType) {}
