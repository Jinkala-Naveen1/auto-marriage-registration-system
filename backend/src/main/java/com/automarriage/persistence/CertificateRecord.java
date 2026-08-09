package com.automarriage.persistence;

import java.time.Instant;
import java.util.UUID;

public record CertificateRecord(
    UUID id,
    UUID applicationId,
    String certificateNumber,
    String verificationCode,
    Instant generatedAt,
    boolean draft) {}
