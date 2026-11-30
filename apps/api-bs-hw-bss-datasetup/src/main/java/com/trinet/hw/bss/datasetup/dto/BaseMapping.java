package com.trinet.hw.bss.datasetup.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDate;

/** A plan's base plan mapping; {@code offeringPlanCode} keys it to its plan and is not sent (the plan carries the code). */
public record BaseMapping(String basePlanCode, Long offeringCarrierId, @JsonIgnore String offeringPlanCode,
                          String basePlanDescription, String offeringPlanDescription, LocalDate effectiveDate) {}
