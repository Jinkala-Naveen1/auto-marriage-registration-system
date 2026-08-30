package com.automarriage.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class TesseractOcrEngineTest {
  private static final String TSV = """
      level\tpage_num\tblock_num\tpar_num\tline_num\tword_num\tleft\ttop\twidth\theight\tconf\ttext
      5\t1\t1\t1\t1\t1\t0\t0\t10\t10\t96.5\tName:
      5\t1\t1\t1\t1\t2\t12\t0\t10\t10\t94.5\tABC
      5\t1\t1\t1\t2\t1\t0\t12\t10\t10\t92.0\tFemale
      """;

  @Test void combinesTsvWordsByLineAndAveragesConfidence() {
    TesseractOcrEngine engine = new TesseractOcrEngine(properties(),
        command -> new OcrCommandResult(0, TSV, false));

    OcrPageResult result = engine.recognize(Path.of("fixture.png"));

    assertThat(result.text()).isEqualTo("Name: ABC\nFemale");
    assertThat(result.confidence()).isEqualTo(94.33, within(0.01));
  }

  @Test void mapsTimeoutAndFailedExitToStableErrors() {
    TesseractOcrEngine timeout = new TesseractOcrEngine(properties(),
        command -> new OcrCommandResult(-1, "", true));
    assertCode(() -> timeout.recognize(Path.of("fixture.png")), "OCR_TIMEOUT");

    TesseractOcrEngine failed = new TesseractOcrEngine(properties(),
        command -> new OcrCommandResult(1, "private diagnostic", false));
    assertCode(() -> failed.recognize(Path.of("fixture.png")), "OCR_ENGINE_FAILED");
  }

  private static OcrProperties properties() {
    return new OcrProperties(Path.of("build/ocr"), 1024, 2, Duration.ofSeconds(2), "tesseract");
  }

  private static org.assertj.core.data.Offset<Double> within(double value) {
    return org.assertj.core.data.Offset.offset(value);
  }

  private static void assertCode(Runnable action, String expected) {
    assertThatThrownBy(action::run).isInstanceOfSatisfying(OcrException.class,
        error -> assertThat(error.code()).isEqualTo(expected));
  }
}
