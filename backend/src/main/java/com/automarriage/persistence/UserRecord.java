package com.automarriage.persistence;

import java.util.UUID;

public record UserRecord(UUID id, String mobileNumber, String role) {}
