package com.trinet.hw.bss.datasetup.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** A BSS benefit type to create, for example as a mapping target (FR-07, DD-2 b). */
public record NewBenefitType(@NotNull(message = "Code is required") @Pattern(regexp = "[A-Z0-9]{2,10}", message = "Code is 2 to 10 capital letters or digits") String code,
                             @NotBlank(message = "Name is required") @Size(max = 100) String name,
                             @Min(0) Integer displaySequence) {}
