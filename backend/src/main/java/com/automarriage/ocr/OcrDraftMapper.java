package com.automarriage.ocr;

import com.automarriage.draft.AddressDraft;
import com.automarriage.draft.ApplicationDraft;
import com.automarriage.draft.MarriageDetailsDraft;
import com.automarriage.draft.PartyDraft;
import com.automarriage.draft.WitnessDraft;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class OcrDraftMapper {
  private static final Set<String> IDENTITY_FIELDS =
      Set.of("name", "dateOfBirth", "address", "gender", "documentIdentifier");
  private static final Set<String> WEDDING_FIELDS =
      Set.of("brideName", "groomName", "weddingDate", "weddingTime", "venue", "place");

  public ApplicationDraft apply(ApplicationDraft draft, OcrDocumentKind kind, UUID witnessId,
      Map<String, String> reviewed) {
    requireSupported(kind == OcrDocumentKind.WEDDING_CARD ? WEDDING_FIELDS : IDENTITY_FIELDS, reviewed);
    return switch (kind) {
      case BRIDE_IDENTITY -> copy(draft, identity(draft.bride(), reviewed), draft.groom(),
          draft.marriage(), draft.witnesses());
      case GROOM_IDENTITY -> copy(draft, draft.bride(), identity(draft.groom(), reviewed),
          draft.marriage(), draft.witnesses());
      case WITNESS_IDENTITY -> copy(draft, draft.bride(), draft.groom(), draft.marriage(),
          witness(draft, witnessId, reviewed));
      case WEDDING_CARD -> wedding(draft, reviewed);
    };
  }

  private static PartyDraft identity(PartyDraft old, Map<String, String> values) {
    old = old == null ? new PartyDraft(null, null, null, null, null) : old;
    return new PartyDraft(value(values, "name", old.legalName()),
        date(values, "dateOfBirth", old.dateOfBirth()), old.mobileNumber(), old.identity(),
        address(values, old.address()));
  }

  private static java.util.List<WitnessDraft> witness(ApplicationDraft draft, UUID id,
      Map<String, String> values) {
    var result = new ArrayList<WitnessDraft>();
    boolean found = false;
    for (WitnessDraft old : draft.witnesses()) {
      if (old.id().equals(id)) {
        found = true;
        result.add(new WitnessDraft(old.id(), value(values, "name", old.legalName()), old.mobileNumber(),
            old.identity(), address(values, old.address())));
      } else result.add(old);
    }
    if (!found) throw new OcrException("OCR_WITNESS_INVALID", "Reviewed witness no longer exists");
    return result;
  }

  private static ApplicationDraft wedding(ApplicationDraft draft, Map<String, String> values) {
    PartyDraft bride = rename(draft.bride(), values.get("brideName"));
    PartyDraft groom = rename(draft.groom(), values.get("groomName"));
    MarriageDetailsDraft old = draft.marriage() == null
        ? new MarriageDetailsDraft(null, null, null, null, null) : draft.marriage();
    MarriageDetailsDraft marriage = new MarriageDetailsDraft(date(values, "weddingDate", old.marriageDate()),
        value(values, "place", old.place()), value(values, "venue", old.venue()), old.category(), old.jurisdiction());
    return copy(draft, bride, groom, marriage, draft.witnesses());
  }

  private static PartyDraft rename(PartyDraft old, String name) {
    if (name == null) return old;
    old = old == null ? new PartyDraft(null, null, null, null, null) : old;
    return new PartyDraft(name, old.dateOfBirth(), old.mobileNumber(), old.identity(), old.address());
  }

  private static AddressDraft address(Map<String, String> values, AddressDraft old) {
    if (!values.containsKey("address")) return old;
    old = old == null ? new AddressDraft(null, null, null, null, null) : old;
    String line1 = values.get("address").strip();
    if (line1.length() > 300) throw new OcrException("OCR_REVIEW_INVALID", "Reviewed address is too long");
    return new AddressDraft(line1, old.line2(), old.city(), old.state(), old.postalCode());
  }

  private static LocalDate date(Map<String, String> values, String key, LocalDate old) {
    if (!values.containsKey(key)) return old;
    try { return LocalDate.parse(values.get(key)); }
    catch (RuntimeException failure) {
      throw new OcrException("OCR_REVIEW_INVALID", "Reviewed " + key + " must use YYYY-MM-DD", failure);
    }
  }

  private static String value(Map<String, String> values, String key, String old) {
    return values.containsKey(key) ? values.get(key).strip() : old;
  }

  private static void requireSupported(Set<String> supported, Map<String, String> values) {
    if (values == null || values.isEmpty())
      throw new OcrException("OCR_REVIEW_INVALID", "At least one reviewed field is required");
    values.forEach((key, value) -> {
      if (!supported.contains(key))
        throw new OcrException("OCR_REVIEW_INVALID", "Unsupported reviewed field: " + key);
      if (value == null || value.isBlank())
        throw new OcrException("OCR_REVIEW_INVALID", "Reviewed field cannot be blank: " + key);
    });
  }

  private static ApplicationDraft copy(ApplicationDraft draft, PartyDraft bride, PartyDraft groom,
      MarriageDetailsDraft marriage, java.util.List<WitnessDraft> witnesses) {
    return new ApplicationDraft(draft.schemaVersion(), draft.application(), bride, groom, marriage,
        witnesses, draft.progress());
  }
}
