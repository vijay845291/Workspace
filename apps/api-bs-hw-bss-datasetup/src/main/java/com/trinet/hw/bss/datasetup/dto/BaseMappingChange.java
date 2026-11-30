package com.trinet.hw.bss.datasetup.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Changes to a plan's base mapping; only the fields sent change. */
public record BaseMappingChange(@Size(max = 32) @Pattern(regexp = "(?s).*\\S.*", message = "Base plan code must not be blank") String basePlanCode,
                                @Size(max = 255) String basePlanDescription,
                                @Size(max = 255) String offeringPlanDescription) {}
