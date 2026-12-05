package com.trinet.hw.bss.datasetup.dto.config;

import com.trinet.hw.bss.datasetup.dto.config.RuleEntryView.Kind;
import jakarta.validation.constraints.Size;

/**
 * A flag or config of a rule set; on create {@code kind} and {@code key} are required, on change only the fields sent change.
 * A FLAG value is "true" or "false".
 */
public record RuleEntryRequest(Kind kind, @Size(max = 255) String key, @Size(max = 255) String value, @Size(max = 255) String description) {}
