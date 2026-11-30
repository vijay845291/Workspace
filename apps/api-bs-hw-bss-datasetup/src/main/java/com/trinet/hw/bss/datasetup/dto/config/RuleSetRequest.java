package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.NotNull;

/** A new rule set for a cohort; it starts on the first day of the new plan year. */
public record RuleSetRequest(@NotNull(message = "Cohort is required") Long cohortId) {}
