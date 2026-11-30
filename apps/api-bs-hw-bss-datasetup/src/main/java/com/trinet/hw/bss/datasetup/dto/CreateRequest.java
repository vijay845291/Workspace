package com.trinet.hw.bss.datasetup.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

/** A new setup for one exchange, open-enrollment quarter and plan year (FR-02); {@code planYearStart} is the first day of the plan year. */
public record CreateRequest(
        @NotBlank(message = "Exchange is required") String exchange,
        @NotBlank(message = "Quarter is required") String quarter,
        @NotNull(message = "Plan year is required") Integer planYear,
        @NotNull(message = "Plan year start is required") LocalDate planYearStart) {}
