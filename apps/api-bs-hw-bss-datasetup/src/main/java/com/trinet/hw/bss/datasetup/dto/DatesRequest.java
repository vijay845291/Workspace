package com.trinet.hw.bss.datasetup.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record DatesRequest(
        @NotNull(message = "Open date is required") LocalDate openDate,
        @NotNull(message = "Close date is required") LocalDate closeDate) {}
