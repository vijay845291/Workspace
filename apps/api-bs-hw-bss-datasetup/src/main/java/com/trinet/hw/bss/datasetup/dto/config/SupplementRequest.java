package com.trinet.hw.bss.datasetup.dto.config;

import com.trinet.hw.bss.datasetup.dto.config.SupplementView.SupplementType;
import jakarta.validation.constraints.Size;

/**
 * A supplement; on create {@code type} and the rule set are required (and the display order for VOLUNTARY), on change only
 * the fields sent change. {@code code} is for EXCESS only; {@code benefitTypeCode} and {@code displayOrder} for VOLUNTARY only.
 */
public record SupplementRequest(SupplementType type, Long offeringRuleSetId, @Size(max = 20) String code,
                                @Size(max = 10) String benefitTypeCode, @Size(max = 255) String description, Integer displayOrder) {}
