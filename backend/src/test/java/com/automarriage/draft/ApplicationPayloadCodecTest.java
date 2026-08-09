package com.automarriage.draft;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ApplicationPayloadCodecTest {
  private final ApplicationPayloadCodec codec = new ApplicationPayloadCodec(new ObjectMapper().findAndRegisterModules());

  @Test
  void currentPayloadRoundTripsWithoutLoss() {
    var draft = new ApplicationDraft(
        1,
        null,
        new PartyDraft("Sita", LocalDate.of(2000, 1, 1), null, null, null),
        new PartyDraft("Ram", LocalDate.of(1999, 1, 1), null, null, null),
        new MarriageDetailsDraft(LocalDate.of(2026, 1, 2), null, "Hyderabad", null, null),
        null,
        DraftProgress.empty());
    var payload = new ApplicationPayload(draft, Map.of());

    assertThat(codec.decode(codec.encode(payload))).isEqualTo(payload);
  }

  @Test
  void prototypePayloadMapsKnownFieldsAndRetainsExcludedValues() {
    var legacy = """
        {"brideName":"Sita","groomName":"Ram","marriageDate":"2026-01-02",
         "venue":"Hyderabad","documentTypes":["BRIDE_ID"],"customOldValue":7}
        """;

    var decoded = codec.decode(legacy);

    assertThat(decoded.draft().bride().legalName()).isEqualTo("Sita");
    assertThat(decoded.draft().groom().legalName()).isEqualTo("Ram");
    assertThat(decoded.draft().marriage().marriageDate()).isEqualTo(LocalDate.of(2026, 1, 2));
    assertThat(decoded.retainedLegacy()).containsKeys("documentTypes", "customOldValue");
  }

  @Test
  void unsupportedVersionFailsExplicitly() {
    assertThatThrownBy(() -> codec.decode("{\"schemaVersion\":99,\"draft\":{}}"))
        .isInstanceOf(DraftSchemaCompatibilityException.class)
        .hasMessageContaining("Unsupported draft schema version: 99");
  }
}
