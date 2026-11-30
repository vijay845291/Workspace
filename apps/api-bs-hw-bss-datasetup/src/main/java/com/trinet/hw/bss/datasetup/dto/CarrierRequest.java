package com.trinet.hw.bss.datasetup.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Create (name and BPL carrier required) or change (only the fields sent change) an offering carrier. */
public record CarrierRequest(@NotBlank(groups = OnCreate.class) @Size(max = 255) @Pattern(regexp = "(?s).*\\S.*", message = "Name must not be blank") String name,
                             @NotBlank(groups = OnCreate.class) @Size(max = 255) @Pattern(regexp = "(?s).*\\S.*", message = "BPL carrier must not be blank") String bplCarrier,
                             @Size(max = 4) String exclMedPlan) {}
