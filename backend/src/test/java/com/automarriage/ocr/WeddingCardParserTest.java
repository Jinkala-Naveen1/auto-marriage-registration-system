package com.automarriage.ocr;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class WeddingCardParserTest {
  private final WeddingCardParser parser = new WeddingCardParser();

  @Test void extractsWeddingFixtureFields() {
    ParsedDocument parsed = parser.parse("""
        DEMO WEDDING INVITATION
        ABC
        &
        XYZ
        Wedding Date: 15 December 2026
        Time: 10:30 AM
        Venue: Demo Convention Hall
        Place: Hyderabad, Telangana
        OCR TEST FIXTURE
        """, 95.0);

    assertThat(parsed.value("brideName")).isEqualTo("ABC");
    assertThat(parsed.value("groomName")).isEqualTo("XYZ");
    assertThat(parsed.value("weddingDate")).isEqualTo("2026-12-15");
    assertThat(parsed.value("weddingTime")).isEqualTo("10:30");
    assertThat(parsed.value("venue")).isEqualTo("Demo Convention Hall");
    assertThat(parsed.value("place")).isEqualTo("Hyderabad, Telangana");
  }
}
