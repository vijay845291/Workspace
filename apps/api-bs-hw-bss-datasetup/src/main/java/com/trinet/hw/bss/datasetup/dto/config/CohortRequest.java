package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A cohort for one open-enrollment quarter; one cohort per quarter (rule COH-01). */
public record CohortRequest(@NotBlank(message = "Quarter is required") @Size(max = 8) String openEnrollmentQuarter) {}
