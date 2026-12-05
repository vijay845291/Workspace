package com.trinet.hw.bss.datasetup.controller;

import com.trinet.hw.bss.datasetup.controller.URLConstants.Rules;
import com.trinet.hw.bss.datasetup.dto.config.CarrierRuleRequest;
import com.trinet.hw.bss.datasetup.dto.config.CarrierRuleView;
import com.trinet.hw.bss.datasetup.dto.config.PrimaryCarriersRequest;
import com.trinet.hw.bss.datasetup.dto.config.RuleEntryRequest;
import com.trinet.hw.bss.datasetup.dto.config.RuleEntryView;
import com.trinet.hw.bss.datasetup.dto.config.RuleSetRequest;
import com.trinet.hw.bss.datasetup.dto.config.RuleSetView;
import com.trinet.hw.bss.datasetup.service.OfferingRuleService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Phase 04, FR-17: rule sets with their flags and configs, and carrier rules. Reads take {@code setupId}, or
 * {@code exchange}, {@code quarter} and {@code planYear} of a live quarter. Writes take the setup they belong to; DELETE
 * takes a row out of the new plan year (a row already in effect ends the day before it starts).
 */
@RestController
@RequestMapping(Rules.ROOT)
@RequiredArgsConstructor
public class RulesController {

    private final OfferingRuleService rules;

    // ---------- rule sets ----------

    @GetMapping(Rules.RULE_SETS)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<RuleSetView> ruleSets(@RequestParam(required = false) Long setupId, @RequestParam(required = false) String exchange,
                                      @RequestParam(required = false) String quarter,
                                      @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear) {
        return rules.ruleSets(setupId, exchange, quarter, planYear);
    }

    @GetMapping(Rules.RULE_SET)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public RuleSetView ruleSet(@PathVariable Long ruleSetId, @RequestParam(required = false) Long setupId,
                               @RequestParam(required = false) String exchange, @RequestParam(required = false) String quarter,
                               @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear) {
        return rules.ruleSet(ruleSetId, setupId, exchange, quarter, planYear);
    }

    @PostMapping(Rules.RULE_SETS)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public RuleSetView createRuleSet(@RequestParam Long setupId, @Valid @RequestBody RuleSetRequest req) {
        return rules.createRuleSet(setupId, req);
    }

    @DeleteMapping(Rules.RULE_SET)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void removeRuleSet(@PathVariable Long ruleSetId, @RequestParam Long setupId) {
        rules.removeRuleSet(setupId, ruleSetId);
    }

    /** A flag or config, told apart by kind (FLAG, CONFIG); a key appears once in a rule set on any date. */
    @PostMapping(Rules.ENTRIES)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public RuleEntryView addEntry(@PathVariable Long ruleSetId, @RequestParam Long setupId, @Valid @RequestBody RuleEntryRequest req) {
        return rules.addEntry(setupId, ruleSetId, req);
    }

    /** The kind names the table the id belongs to, because flags and configs keep their own ids. */
    @PatchMapping(Rules.ENTRY)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public RuleEntryView changeEntry(@PathVariable Long ruleSetId, @PathVariable Long entryId, @RequestParam RuleEntryView.Kind kind,
                                     @RequestParam Long setupId, @Valid @RequestBody RuleEntryRequest req) {
        return rules.changeEntry(setupId, ruleSetId, kind, entryId, req);
    }

    @DeleteMapping(Rules.ENTRY)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void removeEntry(@PathVariable Long ruleSetId, @PathVariable Long entryId, @RequestParam RuleEntryView.Kind kind,
                            @RequestParam Long setupId) {
        rules.removeEntry(setupId, ruleSetId, kind, entryId);
    }

    // ---------- carrier rules ----------

    @GetMapping(Rules.CARRIER_RULES)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public List<CarrierRuleView> carrierRules(@RequestParam(required = false) Long setupId, @RequestParam(required = false) String exchange,
                                              @RequestParam(required = false) String quarter,
                                              @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear,
                                              @RequestParam(required = false) Long ruleSetId,
                                              @RequestParam(required = false) Long carrierId,
                                              @RequestParam(required = false) String benefitTypeCode) {
        return rules.carrierRules(setupId, exchange, quarter, planYear, ruleSetId, carrierId, benefitTypeCode);
    }

    @GetMapping(Rules.CARRIER_RULE)
    @PreAuthorize("hasAuthority('bss-setup:read')")
    public CarrierRuleView carrierRule(@PathVariable Long carrierRuleId, @RequestParam(required = false) Long setupId,
                                       @RequestParam(required = false) String exchange, @RequestParam(required = false) String quarter,
                                       @RequestParam(required = false) @Min(1000) @Max(9999) Integer planYear) {
        return rules.carrierRule(carrierRuleId, setupId, exchange, quarter, planYear);
    }

    @PostMapping(Rules.CARRIER_RULES)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public CarrierRuleView createCarrierRule(@RequestParam Long setupId, @Valid @RequestBody CarrierRuleRequest req) {
        return rules.createCarrierRule(setupId, req);
    }

    @PatchMapping(Rules.CARRIER_RULE)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public CarrierRuleView changeCarrierRule(@PathVariable Long carrierRuleId, @RequestParam Long setupId,
                                             @Valid @RequestBody CarrierRuleRequest req) {
        return rules.changeCarrierRule(setupId, carrierRuleId, req);
    }

    @DeleteMapping(Rules.CARRIER_RULE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public void removeCarrierRule(@PathVariable Long carrierRuleId, @RequestParam Long setupId) {
        rules.removeCarrierRule(setupId, carrierRuleId);
    }

    /** The whole set; rules not listed stop being primary carriers from the new plan year. */
    @PutMapping(Rules.PRIMARY_CARRIERS)
    @PreAuthorize("hasAuthority('bss-setup:phase:edit')")
    public CarrierRuleView setPrimaryCarriers(@PathVariable Long carrierRuleId, @RequestParam Long setupId,
                                              @Valid @RequestBody PrimaryCarriersRequest req) {
        return rules.setPrimaryCarriers(setupId, carrierRuleId, req.carrierRuleIds());
    }
}
