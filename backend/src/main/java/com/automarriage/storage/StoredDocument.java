package com.automarriage.storage;

public record StoredDocument(String storageReference, String sha256, long sizeBytes) {}
