package com.trinet.hw.bss.datasetup.dto.plan;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.Set;

/** Continuing plans a user ends by hand, with one reason for all (FR-12); they join the going-away list as CONFIRMED. */
public record EndPlansRequest(@NotEmpty(message = "Choose at least one plan") Set<String> planCodes,
                              @NotBlank(message = "A reason is required") @Size(max = 1000) String reason) {}
