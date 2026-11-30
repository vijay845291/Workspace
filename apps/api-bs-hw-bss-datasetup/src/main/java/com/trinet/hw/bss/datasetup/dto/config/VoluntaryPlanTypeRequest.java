package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.Size;

/** A voluntary plan type; on create the rule set and display order are required, on change only the fields sent change. */
public record VoluntaryPlanTypeRequest(Long offeringRuleSetId, @Size(max = 10) String benefitTypeCode,
                                       @Size(max = 255) String description, Integer displayOrder) {}
