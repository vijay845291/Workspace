package com.trinet.hw.bss.datasetup.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The same base plan code and base plan description for every listed new plan (FR-13, DD-10 b). */
public record BaseMappingBulkChange(@NotBlank(message = "Base plan code is required") @Size(max = 32) String basePlanCode,
                                    @NotBlank(message = "Base plan description is required") @Size(max = 255) String basePlanDescription) {}
