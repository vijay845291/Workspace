package com.trinet.hw.bss.datasetup.service.impl;

import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.body;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.flag;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.from;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.id;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.idOf;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.status;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.text;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.to;

import com.trinet.hw.bss.datasetup.dto.config.CarrierRuleRequest;
import com.trinet.hw.bss.datasetup.dto.config.CarrierRuleView;
import com.trinet.hw.bss.datasetup.dto.config.RuleConfigRequest;
import com.trinet.hw.bss.datasetup.dto.config.RuleFlagRequest;
import com.trinet.hw.bss.datasetup.dto.config.RuleSetRequest;
import com.trinet.hw.bss.datasetup.dto.config.RuleSetView;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.service.ConfigResourceService;
import com.trinet.hw.bss.datasetup.service.OfferingRuleService;
import com.trinet.hw.bss.datasetup.service.support.ConfigScope;
import com.trinet.hw.bss.datasetup.service.support.ConfigScope.Window;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OfferingRuleServiceImpl implements OfferingRuleService {

    private static final String RULE_SETS = "rule-sets";
    private static final String FLAGS = "rule-flags";
    private static final String CONFIGS = "rule-configs";
    private static final String CARRIER_RULES = "carrier-rules";
    private static final String PRIMARIES = "carrier-rule-primaries";

    private static final String RULE_SET_TABLE = "offering_rule_set";
    private static final String FLAG_TABLE = "offering_rule_flag";
    private static final String CONFIG_TABLE = "offering_rule_config";
    private static final String CARRIER_RULE_TABLE = "carrier_rule";
    private static final String PRIMARY_TABLE = "carrier_rule_primary";
    private static final String RULE_SET_ID = "offering_rule_set_id";

    private final ConfigScope scope;
    private final ConfigResourceService tables;

    // ---------- rule sets ----------

    @Override
    @Transactional(readOnly = true)
    public List<RuleSetView> ruleSets(Long setupId, String exchange, String quarter, Integer planYear) {
        var w = scope.of(setupId, exchange, quarter, planYear);
        return ruleSetViews(scope.rows(RULE_SET_TABLE, w), w);
    }

    @Override
    @Transactional(readOnly = true)
    public RuleSetView ruleSet(Long ruleSetId, Long setupId, String exchange, String quarter, Integer planYear) {
        return ruleSet(ruleSetId, scope.of(setupId, exchange, quarter, planYear));
    }

    @Override
    @Transactional
    public RuleSetView createRuleSet(Long setupId, RuleSetRequest req) {
        var id = idOf(tables.create(RULE_SETS, setupId, body("cohortId", req.cohortId())));
        return ruleSet(id, scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public void removeRuleSet(Long setupId, Long ruleSetId) {
        tables.remove(RULE_SETS, ruleSetId, setupId);
    }

    private RuleSetView ruleSet(Long ruleSetId, Window w) {
        return ruleSetViews(List.of(scope.row(RULE_SET_TABLE, ruleSetId)), w).get(0);
    }

    /** Flags and configs are read once for the whole list. */
    private List<RuleSetView> ruleSetViews(List<Map<String, Object>> sets, Window w) {
        var cohorts = scope.cohorts();
        var flags = scope.rows(FLAG_TABLE, w).stream().collect(Collectors.groupingBy(r -> id(r, RULE_SET_ID)));
        var configs = scope.rows(CONFIG_TABLE, w).stream().collect(Collectors.groupingBy(r -> id(r, RULE_SET_ID)));
        return sets.stream().map(s -> {
            var id = id(s, "id");
            return new RuleSetView(id, cohorts.get(id(s, "cohort_id")), from(s), to(s), status(s, w),
                    flags.getOrDefault(id, List.of()).stream().map(r -> flagView(r, w)).toList(),
                    configs.getOrDefault(id, List.of()).stream().map(r -> configView(r, w)).toList());
        }).toList();
    }

    // ---------- flags and configs ----------

    @Override
    @Transactional
    public RuleSetView.Flag addFlag(Long setupId, Long ruleSetId, RuleFlagRequest req) {
        scope.row(RULE_SET_TABLE, ruleSetId);
        var id = idOf(tables.create(FLAGS, setupId, body("offeringRuleSetId", ruleSetId, "ruleKey", req.ruleKey(),
                "ruleValue", req.ruleValue(), "description", req.description())));
        return flagView(scope.row(FLAG_TABLE, id), scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public RuleSetView.Flag changeFlag(Long setupId, Long ruleSetId, Long flagId, RuleFlagRequest req) {
        requireOf(FLAG_TABLE, flagId, RULE_SET_ID, ruleSetId, "Flag");
        var id = idOf(tables.change(FLAGS, flagId, setupId, body("ruleKey", req.ruleKey(), "ruleValue", req.ruleValue(),
                "description", req.description())));
        return flagView(scope.row(FLAG_TABLE, id), scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public void removeFlag(Long setupId, Long ruleSetId, Long flagId) {
        requireOf(FLAG_TABLE, flagId, RULE_SET_ID, ruleSetId, "Flag");
        tables.remove(FLAGS, flagId, setupId);
    }

    @Override
    @Transactional
    public RuleSetView.Config addConfig(Long setupId, Long ruleSetId, RuleConfigRequest req) {
        scope.row(RULE_SET_TABLE, ruleSetId);
        var id = idOf(tables.create(CONFIGS, setupId, body("offeringRuleSetId", ruleSetId, "configKey", req.configKey(),
                "configValue", req.configValue(), "description", req.description())));
        return configView(scope.row(CONFIG_TABLE, id), scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public RuleSetView.Config changeConfig(Long setupId, Long ruleSetId, Long configId, RuleConfigRequest req) {
        requireOf(CONFIG_TABLE, configId, RULE_SET_ID, ruleSetId, "Config");
        var id = idOf(tables.change(CONFIGS, configId, setupId, body("configKey", req.configKey(), "configValue", req.configValue(),
                "description", req.description())));
        return configView(scope.row(CONFIG_TABLE, id), scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public void removeConfig(Long setupId, Long ruleSetId, Long configId) {
        requireOf(CONFIG_TABLE, configId, RULE_SET_ID, ruleSetId, "Config");
        tables.remove(CONFIGS, configId, setupId);
    }

    private static RuleSetView.Flag flagView(Map<String, Object> r, Window w) {
        return new RuleSetView.Flag(id(r, "id"), text(r, "rule_key"), flag(r, "rule_value"), text(r, "description"), from(r), to(r), status(r, w));
    }

    private static RuleSetView.Config configView(Map<String, Object> r, Window w) {
        return new RuleSetView.Config(id(r, "id"), text(r, "config_key"), text(r, "config_value"), text(r, "description"), from(r), to(r),
                status(r, w));
    }

    // ---------- carrier rules ----------

    @Override
    @Transactional(readOnly = true)
    public List<CarrierRuleView> carrierRules(Long setupId, String exchange, String quarter, Integer planYear, Long ruleSetId,
                                              Long carrierId, String benefitTypeCode) {
        var w = scope.of(setupId, exchange, quarter, planYear);
        Predicate<Map<String, Object>> wanted = r -> (ruleSetId == null || ruleSetId.equals(id(r, RULE_SET_ID)))
                && (carrierId == null || carrierId.equals(id(r, "offering_carrier_id")))
                && (benefitTypeCode == null || benefitTypeCode.equals(text(r, "benefit_type_code")));
        return carrierRuleViews(scope.rows(CARRIER_RULE_TABLE, w).stream().filter(wanted).toList(), w);
    }

    @Override
    @Transactional(readOnly = true)
    public CarrierRuleView carrierRule(Long carrierRuleId, Long setupId, String exchange, String quarter, Integer planYear) {
        return carrierRule(carrierRuleId, scope.of(setupId, exchange, quarter, planYear));
    }

    @Override
    @Transactional
    public CarrierRuleView createCarrierRule(Long setupId, CarrierRuleRequest req) {
        var id = idOf(tables.create(CARRIER_RULES, setupId, carrierRuleBody(req)));
        return carrierRule(id, scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public CarrierRuleView changeCarrierRule(Long setupId, Long carrierRuleId, CarrierRuleRequest req) {
        tables.change(CARRIER_RULES, carrierRuleId, setupId, carrierRuleBody(req));
        return carrierRule(carrierRuleId, scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public void removeCarrierRule(Long setupId, Long carrierRuleId) {
        tables.remove(CARRIER_RULES, carrierRuleId, setupId);
    }

    @Override
    @Transactional
    public CarrierRuleView setPrimaryCarriers(Long setupId, Long carrierRuleId, Set<Long> primaryCarrierRuleIds) {
        scope.row(CARRIER_RULE_TABLE, carrierRuleId);
        var w = scope.ofSetup(setupId);
        var current = scope.inEffectOnStart(PRIMARY_TABLE, w).stream().filter(r -> carrierRuleId.equals(id(r, "carrier_rule_id"))).toList();
        var kept = current.stream().map(r -> id(r, "primary_carrier_rule_id")).collect(Collectors.toSet());
        current.stream().filter(r -> !primaryCarrierRuleIds.contains(id(r, "primary_carrier_rule_id")))
                .forEach(r -> tables.remove(PRIMARIES, id(r, "id"), setupId));
        primaryCarrierRuleIds.stream().filter(p -> !kept.contains(p)).sorted()
                .forEach(p -> tables.create(PRIMARIES, setupId, body("carrierRuleId", carrierRuleId, "primaryCarrierRuleId", p)));
        return carrierRule(carrierRuleId, w);
    }

    private static Map<String, Object> carrierRuleBody(CarrierRuleRequest req) {
        return body("offeringRuleSetId", req.offeringRuleSetId(), "offeringCarrierId", req.offeringCarrierId(),
                "benefitTypeCode", req.benefitTypeCode(), "rule", req.rule(), "restriction", req.restriction(),
                "isPlanDeselectionAvailable", req.isPlanDeselectionAvailable(), "isPrimaryCarrier", req.isPrimaryCarrier(),
                "hqStateCode", req.hqStateCode());
    }

    private CarrierRuleView carrierRule(Long carrierRuleId, Window w) {
        return carrierRuleViews(List.of(scope.row(CARRIER_RULE_TABLE, carrierRuleId)), w).get(0);
    }

    /** Primary links are those in effect on the plan-year start date; names come from one read each. */
    private List<CarrierRuleView> carrierRuleViews(List<Map<String, Object>> rules, Window w) {
        if (rules.isEmpty()) return List.of();
        var carrierOfRule = new HashMap<Long, Long>();
        scope.rowsOfCohort(CARRIER_RULE_TABLE, w.cohortId(), null).forEach(r -> carrierOfRule.put(id(r, "id"), id(r, "offering_carrier_id")));
        rules.forEach(r -> carrierOfRule.putIfAbsent(id(r, "id"), id(r, "offering_carrier_id")));
        var primaries = scope.inEffectOnStart(PRIMARY_TABLE, w).stream()
                .collect(Collectors.groupingBy(r -> id(r, "carrier_rule_id"), Collectors.mapping(r -> id(r, "primary_carrier_rule_id"), Collectors.toList())));
        var carriers = scope.carriers(carrierOfRule.values(), w.planYearStart());
        var ruleSets = scope.ruleSets(w);
        var types = scope.benefitTypes();
        return rules.stream().map(r -> {
            var id = id(r, "id");
            var primary = primaries.getOrDefault(id, List.of()).stream()
                    .map(p -> new CarrierRuleView.Primary(p, carriers.get(carrierOfRule.get(p)))).toList();
            return new CarrierRuleView(id, ruleSets.get(id(r, RULE_SET_ID)), carriers.get(id(r, "offering_carrier_id")),
                    types.apply(text(r, "benefit_type_code")), text(r, "rule"), text(r, "restriction"),
                    flag(r, "is_plan_deselection_available"), flag(r, "is_primary_carrier"), text(r, "hq_state_code"), primary,
                    from(r), to(r), status(r, w));
        }).toList();
    }

    // ---------- helpers ----------

    /** 404 unless row {@code id} of {@code table} points to {@code parentId} through {@code column}. */
    private void requireOf(String table, Long id, String column, Long parentId, String what) {
        if (!Objects.equals(parentId, id(scope.row(table, id), column))) {
            throw ApiException.notFound(what + " " + id + " of rule set " + parentId);
        }
    }

}
