package com.automarriage.ocr;

import java.nio.file.Path;

public record StoredDocument(String reference, String originalFilename, Path path, long size) {}
