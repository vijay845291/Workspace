package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.Size;

/**
 * A carrier rule; on create the rule set, carrier and benefit type are required, on change only the fields sent change.
 */
public record CarrierRuleRequest(Long offeringRuleSetId, Long offeringCarrierId, @Size(max = 10) String benefitTypeCode,
                                 @Size(max = 255) String rule, @Size(max = 16) String restriction,
                                 Boolean isPlanDeselectionAvailable, Boolean isPrimaryCarrier, @Size(max = 4) String hqStateCode) {}
