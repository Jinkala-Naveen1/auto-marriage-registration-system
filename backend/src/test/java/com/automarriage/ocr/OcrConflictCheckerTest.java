package com.automarriage.ocr;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class OcrConflictCheckerTest {
  @Test void ignoresCaseAndRepeatedWhitespaceForNames() {
    assertThat(OcrConflictChecker.sameName("  ABC ", "abc")).isTrue();
    assertThat(OcrConflictChecker.sameName("Witness   One", "witness one")).isTrue();
  }

  @Test void marksDifferentNameAsConflictingWithoutFuzzyAcceptance() {
    ParsedDocument candidate = new ParsedDocument(Map.of(
        "brideName", ExtractedField.recognized("ABC", "ABC", 98.0)));

    ParsedDocument compared = OcrConflictChecker.compare(candidate, "brideName", "ABD");

    assertThat(compared.field("brideName").status()).isEqualTo(ExtractedFieldStatus.CONFLICTING);
    assertThat(compared.warnings()).contains("brideName:NAME_CONFLICT");
  }
}
