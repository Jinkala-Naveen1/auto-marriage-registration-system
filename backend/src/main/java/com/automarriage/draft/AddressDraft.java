package com.automarriage.draft;

import jakarta.validation.constraints.Size;

public record AddressDraft(
    @Size(max = 300) String line1,
    @Size(max = 300) String line2,
    String city,
    String state,
    @Size(max = 12) String postalCode) {}
