package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.Size;

/**
 * A plan of a disability option; the plan must be in the setup quarter. On create the benefit type and plan are required,
 * on change only the fields sent change.
 */
public record DisabilityOptionPlanRequest(@Size(max = 10) String benefitTypeCode, @Size(max = 24) String offeringBenefitPlanCode,
                                          @Size(max = 255) String description, @Size(max = 255) String shortDescription,
                                          Boolean isEmployeePaid, Boolean isPrimaryPlan, Boolean isTaxFree) {}
