package com.automarriage.api;

import java.time.Instant;
import java.util.UUID;
import io.swagger.v3.oas.annotations.media.Schema;

public record ApplicationSummary(
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String applicationNumber,
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String status,
    String brideName,
    String groomName,
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant updatedAt,
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String nextAction,
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String currentStep,
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version) {}
