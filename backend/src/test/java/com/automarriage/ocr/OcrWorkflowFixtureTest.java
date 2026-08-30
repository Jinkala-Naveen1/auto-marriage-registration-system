package com.automarriage.ocr;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class OcrWorkflowFixtureTest {
  @Test void allSyntheticFixturesAreReadableAndTheirExpectedEnglishTextParsesExactly() throws Exception {
    Map<String, String> identities = Map.of(
        "identity-bride-abc-demo.png", "Name: ABC\nDate of Birth: 10 January 1998\nGender: Female\nTest ID: BRIDE-ABC-001\nAddress: 12 Demo Street, Hyderabad, Telangana 500001",
        "identity-groom-xyz-demo.png", "Name: XYZ\nDate of Birth: 20 February 1996\nGender: Male\nTest ID: GROOM-XYZ-001\nAddress: 34 Sample Avenue, Hyderabad, Telangana 500002",
        "identity-witness-one-demo.png", "Name: Witness One\nDate of Birth: 5 March 1988\nGender: Male\nTest ID: WITNESS-ONE-001\nAddress: 1 Demo Lane, Hyderabad, Telangana 500003",
        "identity-witness-two-demo.png", "Name: Witness Two\nDate of Birth: 6 April 1989\nGender: Female\nTest ID: WITNESS-TWO-001\nAddress: 2 Demo Lane, Hyderabad, Telangana 500004",
        "identity-witness-three-demo.png", "Name: Witness Three\nDate of Birth: 7 May 1990\nGender: Male\nTest ID: WITNESS-THREE-001\nAddress: 3 Demo Lane, Hyderabad, Telangana 500005");

    for (var fixture : identities.entrySet()) {
      assertReadable(fixture.getKey());
      ParsedDocument parsed = new IdentityDocumentParser().parse(fixture.getValue(), 99);
      assertThat(parsed.fields().get("name").value()).isNotBlank();
      assertThat(parsed.fields().get("dateOfBirth").status()).isEqualTo(ExtractedFieldStatus.RECOGNIZED);
    }

    assertReadable("wedding-card-abc-xyz.png");
    ParsedDocument wedding = new WeddingCardParser().parse(
        "DEMO WEDDING INVITATION\nABC\n&\nXYZ\nWedding Date: 15 December 2026\nTime: 10:30 AM\nVenue: Demo Convention Hall\nPlace: Hyderabad", 99);
    assertThat(wedding.fields().get("brideName").value()).isEqualTo("ABC");
    assertThat(wedding.fields().get("groomName").value()).isEqualTo("XYZ");
    assertThat(wedding.fields().get("weddingDate").value()).isEqualTo("2026-12-15");
  }

  private static void assertReadable(String name) throws Exception {
    try (InputStream input = OcrWorkflowFixtureTest.class.getResourceAsStream("/ocr/fixtures/" + name)) {
      assertThat(input).as(name).isNotNull();
      assertThat(ImageIO.read(input)).as(name).isNotNull();
    }
  }
}
