package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.Size;

/** A rule config; on create {@code configKey} is required, on change only the fields sent change. */
public record RuleConfigRequest(@Size(max = 255) String configKey, @Size(max = 255) String configValue,
                                @Size(max = 255) String description) {}
