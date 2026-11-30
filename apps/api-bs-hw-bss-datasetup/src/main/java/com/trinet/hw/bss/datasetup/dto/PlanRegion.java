package com.trinet.hw.bss.datasetup.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlanRegion(@NotBlank @Size(max = 10) String region, @Size(max = 10) String subRegion, boolean mandatory) {}
