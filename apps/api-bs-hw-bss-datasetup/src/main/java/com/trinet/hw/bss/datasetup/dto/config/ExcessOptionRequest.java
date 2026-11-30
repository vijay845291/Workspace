package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.Size;

/** An excess option; on create the rule set is required, on change only the fields sent change. */
public record ExcessOptionRequest(Long offeringRuleSetId, @Size(max = 20) String optionCode,
                                  @Size(max = 255) String excessOptionDescription) {}
