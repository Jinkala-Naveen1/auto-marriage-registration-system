package com.automarriage.evidence;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

public final class EvidencePolicy {
  private static final Pattern SAFE_FILENAME =
      Pattern.compile("[A-Za-z0-9][A-Za-z0-9._() -]{0,119}");
  private static final Pattern BASE64_LIKE_PAYLOAD = Pattern.compile("[A-Za-z0-9_-]+");

  public static String safeFilename(String filename) {
    if (filename == null) {
      throw invalidFilename();
    }

    var trimmed = filename.trim();
    if (!SAFE_FILENAME.matcher(trimmed).matches() || looksLikeBase64Payload(trimmed)) {
      throw invalidFilename();
    }
    return trimmed;
  }

  public void requireComplete(Set<EvidenceType> evidenceTypes,
      Set<DeclarationType> declarationTypes) {
    Objects.requireNonNull(evidenceTypes, "evidenceTypes");
    Objects.requireNonNull(declarationTypes, "declarationTypes");

    if (!evidenceTypes.containsAll(EvidenceType.required())) {
      throw new EvidenceException("EVIDENCE_REQUIRED", "All required evidence must be provided");
    }
    if (!declarationTypes.containsAll(DeclarationType.required())) {
      throw new EvidenceException("DECLARATION_REQUIRED", "All declarations must be accepted");
    }
  }

  public void requireApprovalReady(Collection<ApplicationEvidence> evidenceItems) {
    Objects.requireNonNull(evidenceItems, "evidenceItems");
    var acceptedTypes = EnumSet.noneOf(EvidenceType.class);
    for (var evidence : evidenceItems) {
      var item = Objects.requireNonNull(evidence, "evidence item");
      if (item.status() != EvidenceStatus.ACCEPTED) {
        throw reviewIncomplete();
      }
      acceptedTypes.add(item.type());
    }
    if (!acceptedTypes.containsAll(EvidenceType.required())) {
      throw reviewIncomplete();
    }
  }

  private static boolean looksLikeBase64Payload(String filename) {
    return filename.length() >= 32
        && filename.indexOf('.') < 0
        && filename.indexOf(' ') < 0
        && BASE64_LIKE_PAYLOAD.matcher(filename).matches();
  }

  private static EvidenceException invalidFilename() {
    return new EvidenceException("EVIDENCE_METADATA_INVALID", "Evidence filename is invalid");
  }

  private EvidenceException reviewIncomplete() {
    return new EvidenceException("EVIDENCE_REVIEW_INCOMPLETE",
        "Every required evidence item must be accepted");
  }
}
