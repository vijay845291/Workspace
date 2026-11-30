package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

/** A plan year of a cohort; the end is on or after the start and one plan year per start date. */
public record PlanYearRequest(@NotNull(message = "Start date is required") LocalDate startDate,
                              @NotNull(message = "End date is required") LocalDate endDate) {}
