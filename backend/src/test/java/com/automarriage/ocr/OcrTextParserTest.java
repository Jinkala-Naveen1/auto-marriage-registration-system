package com.automarriage.ocr;

import static org.assertj.core.api.Assertions.assertThat;

import com.automarriage.evidence.EvidenceType;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class OcrTextParserTest {
  @Test
  void extractsAadhaarNumberDobAndNameFromIdentityText() {
    String text = """
        GOVERNMENT OF INDIA
        Anjali Rao
        DOB: 12/04/1996
        FEMALE
        1234 5678 9012
        Address: 12 Lake View Road
        Hyderabad Telangana 500001
        """;

    ExtractedFields fields = OcrTextParser.parse(EvidenceType.BRIDE_IDENTITY, text);

    assertThat(fields.identityValue()).isEqualTo("123456789012");
    assertThat(fields.dateOfBirth()).isEqualTo(LocalDate.of(1996, 4, 12));
    assertThat(fields.legalName()).isEqualTo("Anjali Rao");
    assertThat(fields.addressLine1()).isEqualTo("12 Lake View Road");
    assertThat(fields.state()).isEqualTo("TELANGANA");
    assertThat(fields.postalCode()).isEqualTo("500001");
  }

  @Test
  void extractsMarriageDateVenueAndPlaceFromMarriageEvidenceText() {
    String text = """
        Certificate of Marriage
        Date of Marriage: 01/08/2026
        Venue: Community Hall
        Place: Hyderabad
        """;

    ExtractedFields fields = OcrTextParser.parse(EvidenceType.MARRIAGE_EVIDENCE, text);

    assertThat(fields.marriageDate()).isEqualTo(LocalDate.of(2026, 8, 1));
    assertThat(fields.venue()).isEqualTo("Community Hall");
    assertThat(fields.place()).isEqualTo("Hyderabad");
  }

  @Test
  void leavesEverythingBlankRatherThanGuessingOnUnreadableText() {
    ExtractedFields fields = OcrTextParser.parse(EvidenceType.BRIDE_IDENTITY, "asdkj !!! ### garbled text");

    assertThat(fields.identityValue()).isNull();
    assertThat(fields.dateOfBirth()).isNull();
    assertThat(fields.legalName()).isNull();
  }

  @Test
  void ignoresNonExtractableEvidenceTypesAndBlankText() {
    assertThat(OcrTextParser.parse(EvidenceType.ADDRESS_PROOF, "12 Lake View Road")).isEqualTo(ExtractedFields.empty());
    assertThat(OcrTextParser.parse(EvidenceType.BRIDE_IDENTITY, "   ")).isEqualTo(ExtractedFields.empty());
    assertThat(OcrTextParser.parse(EvidenceType.BRIDE_IDENTITY, null)).isEqualTo(ExtractedFields.empty());
  }
}
