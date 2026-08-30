package com.automarriage.ocr;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class IdentityDocumentParserTest {
  private final IdentityDocumentParser parser = new IdentityDocumentParser();

  @Test void extractsAndNormalizesIdentityFixtureFields() {
    ParsedDocument parsed = parser.parse("""
        IDENTITY OCR TEST FIXTURE
        Name: ABC
        Date of Birth: 10 January 1998
        Gender: Female
        Test ID: BRIDE-ABC-001
        Address: 12 Demo Street,
        Hyderabad, Telangana 500001
        SYNTHETIC DATA ONLY
        """, 96.0);

    assertThat(parsed.value("name")).isEqualTo("ABC");
    assertThat(parsed.value("dateOfBirth")).isEqualTo("1998-01-10");
    assertThat(parsed.value("gender")).isEqualTo("FEMALE");
    assertThat(parsed.value("documentIdentifier")).isEqualTo("BRIDE-ABC-001");
    assertThat(parsed.value("address")).isEqualTo("12 Demo Street, Hyderabad, Telangana 500001");
    assertThat(parsed.fields()).allSatisfy((key, field) ->
        assertThat(field.status()).isEqualTo(ExtractedFieldStatus.RECOGNIZED));
  }

  @Test void marksMissingAndInvalidValuesWithoutInventingData() {
    ParsedDocument parsed = parser.parse("Name: Witness One\nDate of Birth: someday", 70.0);

    assertThat(parsed.field("dateOfBirth").status()).isEqualTo(ExtractedFieldStatus.UNCERTAIN);
    assertThat(parsed.field("gender").status()).isEqualTo(ExtractedFieldStatus.MISSING);
    assertThat(parsed.field("address").value()).isNull();
  }
}
