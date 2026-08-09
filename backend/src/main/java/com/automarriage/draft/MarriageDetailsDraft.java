package com.automarriage.draft;

import java.time.LocalDate;

public record MarriageDetailsDraft(
    LocalDate marriageDate,
    String place,
    String venue,
    String category,
    String jurisdiction) {}
