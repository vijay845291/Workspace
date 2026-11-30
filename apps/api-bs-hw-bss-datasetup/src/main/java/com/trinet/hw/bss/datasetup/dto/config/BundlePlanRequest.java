package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.Size;

/** A bundle plan; the base plan must be in the base plan mapping (rule BUN-03). On change only the fields sent change. */
public record BundlePlanRequest(Long offeringCarrierId, @Size(max = 32) String baseBenefitPlanCode,
                                @Size(max = 10) String benefitTypeCode) {}
