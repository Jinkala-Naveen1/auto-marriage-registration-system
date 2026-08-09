package com.automarriage;

import com.automarriage.draft.ApplicationPayload;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Temporary adapter preserving the prototype's existing submission requirements. */
final class LegacySubmissionCompatibility {
  private LegacySubmissionCompatibility() {}

  static void validateComplete(ApplicationPayload payload) {
    var draft = payload.draft();
    required(draft.bride() == null ? null : draft.bride().legalName(), "brideName");
    required(draft.groom() == null ? null : draft.groom().legalName(), "groomName");
    var brideBirth = draft.bride() == null ? null : draft.bride().dateOfBirth();
    var groomBirth = draft.groom() == null ? null : draft.groom().dateOfBirth();
    var marriage = draft.marriage();
    var marriageDate = marriage == null ? null : marriage.marriageDate();
    required(brideBirth, "brideDateOfBirth");
    required(groomBirth, "groomDateOfBirth");
    required(marriageDate, "marriageDate");
    required(marriage == null ? null : marriage.venue(), "venue");
    required(marriage == null ? null : marriage.place(), "address");
    if (Period.between(brideBirth, marriageDate).getYears() < 18
        || Period.between(groomBirth, marriageDate).getYears() < 18) {
      bad("Both applicants must be at least 18");
    }
    if (draft.witnesses().size() < 2) bad("At least two witnesses are required");
    JsonNode documents = payload.retainedLegacy().get("documentTypes");
    List<String> required = List.of("BRIDE_ID", "GROOM_ID", "WITNESS_ID", "MARRIAGE_PHOTO");
    if (documents == null || !documents.isArray()
        || required.stream().anyMatch(type -> !contains(documents, type))) {
      bad("Required documents are missing");
    }
  }

  private static boolean contains(JsonNode array, String expected) {
    for (JsonNode value : array) if (expected.equals(value.asText())) return true;
    return false;
  }

  private static void required(Object value, String field) {
    if (value == null || value.toString().isBlank()) bad(field + " is required");
  }

  private static void bad(String message) {
    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
  }
}
