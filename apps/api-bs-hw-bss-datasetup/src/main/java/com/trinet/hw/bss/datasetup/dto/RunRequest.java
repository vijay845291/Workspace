package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.model.Stage;
import jakarta.validation.constraints.NotNull;

public record RunRequest(@NotNull(message = "Stage is required") Stage stage, String area) {}
