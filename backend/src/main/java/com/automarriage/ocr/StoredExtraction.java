package com.automarriage.ocr;

import java.time.Instant;
import java.util.UUID;

public record StoredExtraction(UUID id, ExtractedFields fields, Instant createdAt) {}
