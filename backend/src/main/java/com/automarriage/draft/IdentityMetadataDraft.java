package com.automarriage.draft;

import jakarta.validation.constraints.Size;

public record IdentityMetadataDraft(
    @Size(max = 100) String type,
    @Size(max = 100) String value) {}
