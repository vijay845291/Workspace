package com.trinet.hw.bss.datasetup.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Runs a saved rule ({@code ruleId}, its newest version) or an unsaved {@code draft} against a setup; exactly one of the two. */
public record RuleTestRun(@NotNull(message = "Setup is required") Long setupId,
                          @Pattern(regexp = "[A-Z]{3}-\\d{2}", message = "Rule ID looks like BUN-09") String ruleId,
                          @Valid RuleInput draft) {}
