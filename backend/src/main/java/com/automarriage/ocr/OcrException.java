package com.automarriage.ocr;

public class OcrException extends RuntimeException {
  private final String code;

  public OcrException(String code, String message) {
    super(message);
    this.code = code;
  }

  public OcrException(String code, String message, Throwable cause) {
    super(message, cause);
    this.code = code;
  }

  public String code() { return code; }
}
