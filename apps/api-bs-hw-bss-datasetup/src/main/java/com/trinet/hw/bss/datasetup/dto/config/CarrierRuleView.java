package com.trinet.hw.bss.datasetup.dto.config;

import com.trinet.hw.bss.datasetup.dto.CarrierRef;
import com.trinet.hw.bss.datasetup.dto.common.BenefitTypeRef;
import com.trinet.hw.bss.datasetup.dto.common.RuleSetRef;
import com.trinet.hw.bss.datasetup.model.RowStatus;
import java.time.LocalDate;
import java.util.List;

/**
 * How one offering carrier is offered for one benefit type under a rule set (FR-17). {@code primaryCarriers} are the
 * carrier rules this one depends on as its primary carriers.
 */
public record CarrierRuleView(Long id, RuleSetRef ruleSet, CarrierRef carrier, BenefitTypeRef benefitType, String rule,
                              String restriction, Boolean planDeselectionAvailable, Boolean primaryCarrier, String hqStateCode,
                              List<Primary> primaryCarriers, LocalDate effectiveFrom, LocalDate effectiveTo, RowStatus status) {

    /** {@code carrierRuleId} is the primary carrier rule; {@code carrier} its carrier. */
    public record Primary(Long carrierRuleId, CarrierRef carrier) {}
}
