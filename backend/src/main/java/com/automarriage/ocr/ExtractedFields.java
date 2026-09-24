package com.automarriage.ocr;

import java.time.LocalDate;

public record ExtractedFields(
    String legalName,
    LocalDate dateOfBirth,
    String identityValue,
    String addressLine1,
    String city,
    String state,
    String postalCode,
    LocalDate marriageDate,
    String venue,
    String place) {
  static ExtractedFields empty() {
    return new ExtractedFields(null, null, null, null, null, null, null, null, null, null);
  }
}
