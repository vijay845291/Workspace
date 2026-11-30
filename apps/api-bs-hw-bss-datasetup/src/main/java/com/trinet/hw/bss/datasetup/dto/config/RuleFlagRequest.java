package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.Size;

/** A rule flag; on create {@code ruleKey} is required, on change only the fields sent change. */
public record RuleFlagRequest(@Size(max = 255) String ruleKey, Boolean ruleValue, @Size(max = 255) String description) {}
