package com.automarriage.ocr;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties("app.ocr")
@Validated
public record OcrProperties(
    @NotNull Path storageRoot,
    @Min(1) long maximumUploadBytes,
    @Min(1) int maximumPdfPages,
    @NotNull Duration processTimeout,
    @NotBlank String executable) {
  public OcrProperties {
    if (processTimeout != null && (processTimeout.isZero() || processTimeout.isNegative())) {
      throw new IllegalArgumentException("processTimeout must be positive");
    }
  }
}
