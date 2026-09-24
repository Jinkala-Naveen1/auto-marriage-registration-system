package com.automarriage.ocr;

import com.automarriage.evidence.EvidenceType;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Best-effort field extraction from raw OCR text. Every pattern here is a heuristic tuned against
 * the general shape of an Indian Aadhaar card or a marriage certificate/invitation photo; none of
 * it is guaranteed, and every extractor leaves a field null rather than guess when unsure.
 */
final class OcrTextParser {
  private static final Pattern AADHAAR = Pattern.compile("\\b(\\d{4}\\s?\\d{4}\\s?\\d{4})\\b");
  private static final Pattern DOB_LABELLED = Pattern.compile(
      "(?i)\\b(?:DOB|D\\.O\\.B|Date of Birth)\\b\\s*[:\\-]?\\s*(\\d{1,2}[/\\-]\\d{1,2}[/\\-]\\d{4})");
  private static final Pattern DATE_ANY = Pattern.compile("\\b(\\d{1,2}[/\\-]\\d{1,2}[/\\-]\\d{4})\\b");
  private static final Pattern MARRIAGE_DATE_LABELLED = Pattern.compile(
      "(?i)\\b(?:Date of Marriage|Marriage Date|Married on)\\b\\s*[:\\-]?\\s*(\\d{1,2}[/\\-]\\d{1,2}[/\\-]\\d{4})");
  private static final Pattern VENUE_LABELLED = Pattern.compile("(?i)\\bVenue\\b\\s*[:\\-]\\s*(.+)");
  private static final Pattern PLACE_LABELLED = Pattern.compile("(?i)\\bPlace\\b\\s*[:\\-]\\s*(.+)");
  private static final Pattern ADDRESS_LABELLED = Pattern.compile("(?i)\\bAddress\\b\\s*[:\\-]\\s*(.*)");
  private static final Pattern POSTAL_CODE = Pattern.compile("\\b(\\d{6})\\b");
  private static final Set<String> NAME_STOP_WORDS = Set.of(
      "GOVERNMENT OF INDIA", "UNIQUE IDENTIFICATION AUTHORITY OF INDIA", "AADHAAR", "MALE", "FEMALE",
      "DOB", "ADDRESS", "GOVT OF INDIA");
  private static final List<String> INDIAN_STATES = List.of(
      "TELANGANA", "ANDHRA PRADESH", "KARNATAKA", "TAMIL NADU", "MAHARASHTRA", "KERALA", "DELHI",
      "UTTAR PRADESH", "WEST BENGAL", "GUJARAT", "RAJASTHAN", "MADHYA PRADESH", "BIHAR", "PUNJAB",
      "HARYANA", "ODISHA", "ASSAM", "JHARKHAND", "CHHATTISGARH", "UTTARAKHAND", "GOA");
  private static final DateTimeFormatter[] DATE_FORMATS = {
      DateTimeFormatter.ofPattern("dd/MM/yyyy"), DateTimeFormatter.ofPattern("dd-MM-yyyy"),
  };

  private OcrTextParser() {}

  static ExtractedFields parse(EvidenceType type, String rawText) {
    if (rawText == null || rawText.isBlank()) {
      return ExtractedFields.empty();
    }
    String[] lines = rawText.lines().map(String::strip).filter(line -> !line.isEmpty()).toArray(String[]::new);
    return switch (type) {
      case BRIDE_IDENTITY, GROOM_IDENTITY -> identity(rawText, lines);
      case MARRIAGE_EVIDENCE -> marriage(rawText, lines);
      default -> ExtractedFields.empty();
    };
  }

  private static ExtractedFields identity(String rawText, String[] lines) {
    String identityValue = firstGroup(AADHAAR, rawText);
    if (identityValue != null) {
      identityValue = identityValue.replaceAll("\\s+", "");
    }
    LocalDate dateOfBirth = firstDate(DOB_LABELLED, rawText);
    String legalName = nameBeforeDobLine(lines);
    String addressLine1 = firstGroup(ADDRESS_LABELLED, rawText);
    String postalCode = firstGroup(POSTAL_CODE, rawText);
    String state = findState(rawText);
    return new ExtractedFields(legalName, dateOfBirth, identityValue,
        blankToNull(addressLine1), null, state, postalCode, null, null, null);
  }

  private static ExtractedFields marriage(String rawText, String[] lines) {
    LocalDate marriageDate = firstDate(MARRIAGE_DATE_LABELLED, rawText);
    if (marriageDate == null) {
      marriageDate = firstDate(DATE_ANY, rawText);
    }
    String venue = blankToNull(firstGroup(VENUE_LABELLED, rawText));
    String place = blankToNull(firstGroup(PLACE_LABELLED, rawText));
    return new ExtractedFields(null, null, null, null, null, null, null, marriageDate, venue, place);
  }

  private static String nameBeforeDobLine(String[] lines) {
    for (int index = 0; index < lines.length; index++) {
      if (DOB_LABELLED.matcher(lines[index]).find() || lines[index].toUpperCase().contains("DOB")) {
        for (int candidate = index - 1; candidate >= 0; candidate--) {
          String line = lines[candidate];
          if (looksLikeName(line)) {
            return line;
          }
        }
      }
    }
    return null;
  }

  private static boolean looksLikeName(String line) {
    String upper = line.toUpperCase();
    if (NAME_STOP_WORDS.stream().anyMatch(upper::contains)) {
      return false;
    }
    return line.matches("[A-Za-z][A-Za-z .]{2,49}") && line.length() >= 3;
  }

  private static String findState(String text) {
    String upper = text.toUpperCase();
    return INDIAN_STATES.stream().filter(upper::contains).findFirst().orElse(null);
  }

  private static String firstGroup(Pattern pattern, String text) {
    if (text == null) {
      return null;
    }
    Matcher matcher = pattern.matcher(text);
    return matcher.find() ? matcher.group(1).strip() : null;
  }

  private static LocalDate firstDate(Pattern pattern, String text) {
    String match = firstGroup(pattern, text);
    if (match == null) {
      return null;
    }
    for (DateTimeFormatter format : DATE_FORMATS) {
      try {
        return LocalDate.parse(match, format);
      } catch (java.time.format.DateTimeParseException ignored) {
        // try the next format
      }
    }
    return null;
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value;
  }
}
