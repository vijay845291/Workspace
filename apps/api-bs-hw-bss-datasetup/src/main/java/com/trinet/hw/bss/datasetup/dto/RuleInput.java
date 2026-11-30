package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.model.CheckResult.Severity;
import com.trinet.hw.bss.datasetup.model.Stage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.Set;

public record RuleInput(
        @NotBlank @Pattern(regexp = "[A-Z]{3}-\\d{2}", message = "Rule ID looks like BUN-09") String ruleId,
        @NotBlank(message = "Area is required") String area,
        @NotBlank(message = "Title is required") String title,
        String fix,
        @NotNull(message = "Severity is required") Severity severity,
        @NotEmpty(message = "Choose at least one stage") Set<Stage> stages,
        String sql,
        String owner) {}
