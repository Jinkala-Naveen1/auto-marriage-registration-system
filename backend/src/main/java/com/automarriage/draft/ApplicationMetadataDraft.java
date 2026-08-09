package com.automarriage.draft;

import jakarta.validation.constraints.Size;

public record ApplicationMetadataDraft(
    @Size(max = 100) String applicationType,
    @Size(max = 100) String jurisdiction,
    @Size(max = 100) String registrationOffice) {}
