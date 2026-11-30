package com.trinet.hw.bss.datasetup.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record WindowRequest(
        @NotBlank(message = "Exchange is required") String exchange,
        @NotBlank(message = "Quarter is required") String quarter,
        @NotNull(message = "Plan year is required") Integer planYear,
        @NotNull(message = "Open date is required") LocalDate openDate,
        @NotNull(message = "Close date is required") LocalDate closeDate) {}
