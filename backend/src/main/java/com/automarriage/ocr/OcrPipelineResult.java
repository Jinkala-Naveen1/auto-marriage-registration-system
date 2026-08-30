package com.automarriage.ocr;

public record OcrPipelineResult(
    String rawText, double confidence, ParsedDocument parsed, String engineVersion, String parserVersion) {}
