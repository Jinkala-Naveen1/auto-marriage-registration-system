package com.automarriage.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.DraftProgress;
import com.automarriage.draft.PartyDraft;
import com.automarriage.draft.WitnessDraft;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OcrDraftMapperTest {
  private final OcrDraftMapper mapper = new OcrDraftMapper();

  @Test void mapsOnlyReviewedBrideIdentityValues() {
    ApplicationDraft draft = new ApplicationDraft(1, null,
        new PartyDraft("Old", null, "9999999999", null, null), null, null, List.of(), DraftProgress.empty());

    ApplicationDraft mapped = mapper.apply(draft, OcrDocumentKind.BRIDE_IDENTITY, null,
        Map.of("name", "ABC", "dateOfBirth", "1998-04-03", "address", "1 Demo Road"));

    assertThat(mapped.bride().legalName()).isEqualTo("ABC");
    assertThat(mapped.bride().dateOfBirth()).isEqualTo(LocalDate.of(1998, 4, 3));
    assertThat(mapped.bride().mobileNumber()).isEqualTo("9999999999");
    assertThat(mapped.bride().address().line1()).isEqualTo("1 Demo Road");
  }

  @Test void mapsWitnessByStableIdAndRejectsUnknownFields() {
    UUID target = UUID.randomUUID();
    UUID other = UUID.randomUUID();
    ApplicationDraft draft = new ApplicationDraft(1, null, null, null, null,
        List.of(new WitnessDraft(other, "Other", null, null, null),
            new WitnessDraft(target, "Old", null, null, null)), DraftProgress.empty());

    ApplicationDraft mapped = mapper.apply(draft, OcrDocumentKind.WITNESS_IDENTITY, target,
        Map.of("name", "Witness One"));

    assertThat(mapped.witnesses().get(0).legalName()).isEqualTo("Other");
    assertThat(mapped.witnesses().get(1).legalName()).isEqualTo("Witness One");
    assertThatThrownBy(() -> mapper.apply(draft, OcrDocumentKind.WITNESS_IDENTITY, target,
        Map.of("mobileNumber", "1234567890"))).isInstanceOf(OcrException.class)
        .hasMessageContaining("Unsupported reviewed field");
  }
}
