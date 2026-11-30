package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.config.CarrierRuleRequest;
import com.trinet.hw.bss.datasetup.dto.config.CarrierRuleView;
import com.trinet.hw.bss.datasetup.dto.config.RuleConfigRequest;
import com.trinet.hw.bss.datasetup.dto.config.RuleFlagRequest;
import com.trinet.hw.bss.datasetup.dto.config.RuleSetRequest;
import com.trinet.hw.bss.datasetup.dto.config.RuleSetView;
import java.util.List;
import java.util.Set;

/**
 * Phase 04, FR-17: rule sets with their flags and configs, and carrier rules with their primary carriers. Reads take a
 * setup (every row of its cohort, with status) or a live quarter (rows in effect on its plan-year start date). Writes take
 * the setup they belong to: new rows start on its plan-year start date, a changed row already in effect gets a new
 * version from then, and a removed row already in effect ends the day before.
 */
public interface OfferingRuleService {

    List<RuleSetView> ruleSets(Long setupId, String exchange, String quarter, Integer planYear);

    RuleSetView ruleSet(Long ruleSetId, Long setupId, String exchange, String quarter, Integer planYear);

    RuleSetView createRuleSet(Long setupId, RuleSetRequest req);

    /** Cascades to its flags, configs, carrier rules, supplements and bundle quarters. */
    void removeRuleSet(Long setupId, Long ruleSetId);

    RuleSetView.Flag addFlag(Long setupId, Long ruleSetId, RuleFlagRequest req);

    RuleSetView.Flag changeFlag(Long setupId, Long ruleSetId, Long flagId, RuleFlagRequest req);

    void removeFlag(Long setupId, Long ruleSetId, Long flagId);

    RuleSetView.Config addConfig(Long setupId, Long ruleSetId, RuleConfigRequest req);

    RuleSetView.Config changeConfig(Long setupId, Long ruleSetId, Long configId, RuleConfigRequest req);

    void removeConfig(Long setupId, Long ruleSetId, Long configId);

    /** Filters are optional. */
    List<CarrierRuleView> carrierRules(Long setupId, String exchange, String quarter, Integer planYear, Long ruleSetId,
                                       Long carrierId, String benefitTypeCode);

    CarrierRuleView carrierRule(Long carrierRuleId, Long setupId, String exchange, String quarter, Integer planYear);

    CarrierRuleView createCarrierRule(Long setupId, CarrierRuleRequest req);

    CarrierRuleView changeCarrierRule(Long setupId, Long carrierRuleId, CarrierRuleRequest req);

    void removeCarrierRule(Long setupId, Long carrierRuleId);

    /** The whole set of primary carrier rules for the new plan year; each must be in the same rule set. */
    CarrierRuleView setPrimaryCarriers(Long setupId, Long carrierRuleId, Set<Long> primaryCarrierRuleIds);
}
