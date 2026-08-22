package com.automarriage.storage;

import java.io.InputStream;

public record DocumentDownload(String filename, String mediaType, long sizeBytes, InputStream content) {}
