package com.automarriage.draft;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record WitnessDraft(
    UUID id,
    @NotBlank @Size(max = 200) String legalName,
    @Pattern(regexp = "^\\d{10}$") String mobileNumber,
    @Valid IdentityMetadataDraft identity,
    @Valid AddressDraft address) {}
