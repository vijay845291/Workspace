package com.trinet.hw.bss.datasetup.service.impl;

import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.body;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.from;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.id;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.idOf;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.status;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.text;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.to;

import com.trinet.hw.bss.datasetup.dto.common.DisabilityOptionRef;
import com.trinet.hw.bss.datasetup.dto.common.RuleSetRef;
import com.trinet.hw.bss.datasetup.dto.config.BundlePlanRequest;
import com.trinet.hw.bss.datasetup.dto.config.BundlePlanView;
import com.trinet.hw.bss.datasetup.dto.config.BundleQuarterRequest;
import com.trinet.hw.bss.datasetup.dto.config.BundleRequest;
import com.trinet.hw.bss.datasetup.dto.config.BundleView;
import com.trinet.hw.bss.datasetup.dto.config.DefaultPlansRequest;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.service.BundleService;
import com.trinet.hw.bss.datasetup.service.ConfigResourceService;
import com.trinet.hw.bss.datasetup.service.support.ConfigScope;
import com.trinet.hw.bss.datasetup.service.support.ConfigScope.Window;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BundleServiceImpl implements BundleService {

    private static final String BUNDLES = "bundles";
    private static final String PLANS = "bundle-plans";
    private static final String QUARTERS = "cohort-bundles";
    private static final String NAICS = "naics-default-bundles";
    private static final String OPTIONS = "bundle-disability-options";
    private static final String DEFAULTS = "life-disability-default-plans";

    private static final String BUNDLE_TABLE = "bundle";
    private static final String PLAN_TABLE = "bundle_plan";
    private static final String QUARTER_TABLE = "cohort_bundle";
    private static final String NAICS_TABLE = "naics_default_bundle";
    private static final String OPTION_TABLE = "bundle_disability_option";
    private static final String DEFAULT_TABLE = "bundle_life_disability_default_plan";
    private static final String BUNDLE_ID = "bundle_id";

    private final ConfigScope scope;
    private final ConfigResourceService tables;

    // ---------- bundles ----------

    @Override
    @Transactional(readOnly = true)
    public List<BundleView> bundles(Long setupId, String exchange, String quarter, Integer planYear) {
        var w = scope.of(setupId, exchange, quarter, planYear);
        return views(scope.rows(BUNDLE_TABLE, w), w);
    }

    @Override
    @Transactional(readOnly = true)
    public BundleView bundle(Long bundleId, Long setupId, String exchange, String quarter, Integer planYear) {
        return bundle(bundleId, scope.of(setupId, exchange, quarter, planYear));
    }

    @Override
    @Transactional
    public BundleView create(Long setupId, BundleRequest req) {
        var id = idOf(tables.create(BUNDLES, setupId, body("name", req.name(), "bundleType", req.bundleType())));
        return bundle(id, scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public BundleView change(Long setupId, Long bundleId, BundleRequest req) {
        tables.change(BUNDLES, bundleId, setupId, body("name", req.name(), "bundleType", req.bundleType()));
        return bundle(bundleId, scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public void remove(Long setupId, Long bundleId) {
        tables.remove(BUNDLES, bundleId, setupId);
    }

    private BundleView bundle(Long bundleId, Window w) {
        return views(List.of(scope.row(BUNDLE_TABLE, bundleId)), w).get(0);
    }

    /**
     * Quarters are the bundle's links to the window's cohort; plan counts, NAICS codes, disability options and default
     * plans are those in effect on the plan-year start date. One read per table for the whole list.
     */
    private List<BundleView> views(List<Map<String, Object>> bundles, Window w) {
        if (bundles.isEmpty()) return List.of();
        var planCounts = scope.inEffectOnStart(PLAN_TABLE, w).stream().collect(Collectors.groupingBy(r -> id(r, BUNDLE_ID), Collectors.counting()));
        var quarters = quarterViews(scope.rows(QUARTER_TABLE, w), w).stream().collect(Collectors.groupingBy(QuarterOfBundle::bundleId));
        var optionNames = disabilityOptionNames(w);
        var options = scope.inEffectOnStart(OPTION_TABLE, w).stream().collect(Collectors.groupingBy(r -> id(r, BUNDLE_ID),
                Collectors.mapping(r -> optionNames.get(id(r, "disability_option_id")), Collectors.toList())));
        var defaultRows = scope.inEffectOnStart(DEFAULT_TABLE, w);
        var plans = scope.plans(w.quarter(), defaultRows.stream().map(r -> text(r, "offering_benefit_plan_code")).toList());
        var types = scope.benefitTypes();
        var defaults = defaultRows.stream().collect(Collectors.groupingBy(r -> id(r, BUNDLE_ID), Collectors.mapping(
                r -> new BundleView.DefaultPlan(types.apply(text(r, "benefit_type_code")), plans.apply(text(r, "offering_benefit_plan_code"))),
                Collectors.toList())));
        return bundles.stream().map(b -> {
            var id = id(b, "id");
            return new BundleView(id, text(b, "name"), text(b, "bundle_type"), from(b), to(b), status(b, w), planCounts.getOrDefault(id, 0L),
                    quarters.getOrDefault(id, List.of()).stream().map(QuarterOfBundle::quarter).toList(),
                    options.getOrDefault(id, List.of()).stream().filter(Objects::nonNull)
                            .sorted(Comparator.comparing(DisabilityOptionRef::id)).toList(),
                    defaults.getOrDefault(id, List.of()).stream()
                            .sorted(Comparator.comparing(d -> d.benefitType().code())).toList());
        }).toList();
    }

    private Map<Long, DisabilityOptionRef> disabilityOptionNames(Window w) {
        return scope.rowsOfCohort("disability_option", w.cohortId(), null).stream()
                .collect(Collectors.toMap(r -> id(r, "id"), r -> new DisabilityOptionRef(id(r, "id"), text(r, "description"))));
    }

    // ---------- plans ----------

    @Override
    @Transactional(readOnly = true)
    public Page<BundlePlanView> plans(Long bundleId, Long setupId, String exchange, String quarter, Integer planYear, String search,
                                      String benefitTypeCode, Pageable pageable) {
        var w = scope.of(setupId, exchange, quarter, planYear);
        scope.row(BUNDLE_TABLE, bundleId);
        var rows = scope.rows(PLAN_TABLE, w).stream()
                .filter(r -> bundleId.equals(id(r, BUNDLE_ID)))
                .filter(r -> benefitTypeCode == null || benefitTypeCode.equals(text(r, "benefit_type_code")))
                .toList();
        var text = search == null || search.isBlank() ? null : search.trim().toUpperCase(Locale.ROOT);
        var all = planViews(rows, w).stream()
                .filter(v -> text == null || v.basePlan().code().toUpperCase(Locale.ROOT).contains(text)
                        || (v.carrier() != null && v.carrier().name() != null && v.carrier().name().toUpperCase(Locale.ROOT).contains(text)))
                .sorted(Comparator.comparing((BundlePlanView v) -> v.basePlan().code()).thenComparing(BundlePlanView::id))
                .toList();
        if (pageable.isUnpaged()) return new PageImpl<>(all);
        int from = (int) Math.min(pageable.getOffset(), all.size());
        int to = Math.min(from + pageable.getPageSize(), all.size());
        return new PageImpl<>(all.subList(from, to), pageable, all.size());
    }

    @Override
    @Transactional
    public BundlePlanView addPlan(Long setupId, Long bundleId, BundlePlanRequest req) {
        scope.row(BUNDLE_TABLE, bundleId);
        var id = idOf(tables.create(PLANS, setupId, body(
                "bundleId", bundleId, "offeringCarrierId", req.offeringCarrierId(), "baseBenefitPlanCode", req.baseBenefitPlanCode(),
                "benefitTypeCode", req.benefitTypeCode())));
        return planView(id, scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public BundlePlanView changePlan(Long setupId, Long bundleId, Long planId, BundlePlanRequest req) {
        requireOfBundle(PLAN_TABLE, planId, bundleId, "Plan");
        var id = idOf(tables.change(PLANS, planId, setupId, body("offeringCarrierId", req.offeringCarrierId(),
                "baseBenefitPlanCode", req.baseBenefitPlanCode(), "benefitTypeCode", req.benefitTypeCode())));
        return planView(id, scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public void removePlan(Long setupId, Long bundleId, Long planId) {
        requireOfBundle(PLAN_TABLE, planId, bundleId, "Plan");
        tables.remove(PLANS, planId, setupId);
    }

    private BundlePlanView planView(long id, Window w) {
        return planViews(List.of(scope.row(PLAN_TABLE, id)), w).get(0);
    }

    private List<BundlePlanView> planViews(List<Map<String, Object>> rows, Window w) {
        var carriers = scope.carriers(rows.stream().map(r -> id(r, "offering_carrier_id")).toList(), w.planYearStart());
        var basePlans = scope.basePlans(rows.stream().map(r -> text(r, "base_benefit_plan_code")).toList(), w.planYearStart());
        var types = scope.benefitTypes();
        return rows.stream().map(r -> new BundlePlanView(id(r, "id"), basePlans.apply(text(r, "base_benefit_plan_code")),
                carriers.get(id(r, "offering_carrier_id")), types.apply(text(r, "benefit_type_code")), from(r), to(r), status(r, w))).toList();
    }

    // ---------- quarters and NAICS codes ----------

    @Override
    @Transactional
    public BundleView.Quarter addQuarter(Long setupId, Long bundleId, BundleQuarterRequest req) {
        scope.row(BUNDLE_TABLE, bundleId);
        var id = idOf(tables.create(QUARTERS, setupId, body("cohortId", req.cohortId(), "offeringRuleSetId", req.offeringRuleSetId(),
                "bundleId", bundleId)));
        return quarter(id, scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public BundleView.Quarter changeQuarter(Long setupId, Long bundleId, Long quarterId, BundleQuarterRequest req) {
        requireOfBundle(QUARTER_TABLE, quarterId, bundleId, "Quarter");
        tables.change(QUARTERS, quarterId, setupId, body("cohortId", req.cohortId(), "offeringRuleSetId", req.offeringRuleSetId()));
        return quarter(quarterId, scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public void removeQuarter(Long setupId, Long bundleId, Long quarterId) {
        requireOfBundle(QUARTER_TABLE, quarterId, bundleId, "Quarter");
        tables.remove(QUARTERS, quarterId, setupId);
    }

    @Override
    @Transactional
    public BundleView.Quarter setNaicsCodes(Long setupId, Long bundleId, Long quarterId, Set<String> codes) {
        requireOfBundle(QUARTER_TABLE, quarterId, bundleId, "Quarter");
        var w = scope.ofSetup(setupId);
        var wanted = codes.stream().map(String::trim).filter(c -> !c.isEmpty()).collect(Collectors.toSet());
        var current = scope.inEffectOnStart(NAICS_TABLE, w).stream().filter(r -> quarterId.equals(id(r, "cohort_bundle_id"))).toList();
        var kept = new HashSet<String>();
        for (var row : current) {
            if (wanted.contains(text(row, "naics_code"))) kept.add(text(row, "naics_code"));
            else tables.remove(NAICS, id(row, "id"), setupId);
        }
        wanted.stream().filter(c -> !kept.contains(c)).sorted()
                .forEach(c -> tables.create(NAICS, setupId, body("cohortBundleId", quarterId, "naicsCode", c)));
        return quarter(quarterId, w);
    }

    private BundleView.Quarter quarter(long id, Window w) {
        return quarterViews(List.of(scope.row(QUARTER_TABLE, id)), w).get(0).quarter();
    }

    private record QuarterOfBundle(Long bundleId, BundleView.Quarter quarter) {}

    private List<QuarterOfBundle> quarterViews(List<Map<String, Object>> rows, Window w) {
        if (rows.isEmpty()) return List.of();
        var cohorts = scope.cohorts();
        var naics = scope.inEffectOnStart(NAICS_TABLE, w).stream().collect(Collectors.groupingBy(r -> id(r, "cohort_bundle_id"),
                Collectors.mapping(r -> text(r, "naics_code"), Collectors.toList())));
        return rows.stream().map(r -> {
            var id = id(r, "id");
            var cohort = cohorts.get(id(r, "cohort_id"));
            var ruleSet = new RuleSetRef(id(r, "offering_rule_set_id"), cohort == null ? null : cohort.quarter());
            return new QuarterOfBundle(id(r, BUNDLE_ID), new BundleView.Quarter(id, cohort, ruleSet,
                    naics.getOrDefault(id, List.of()).stream().sorted().toList(), from(r), to(r), status(r, w)));
        }).toList();
    }

    // ---------- disability options and default plans ----------

    @Override
    @Transactional
    public BundleView setDisabilityOptions(Long setupId, Long bundleId, Set<Long> disabilityOptionIds) {
        scope.row(BUNDLE_TABLE, bundleId);
        var w = scope.ofSetup(setupId);
        var current = scope.inEffectOnStart(OPTION_TABLE, w).stream().filter(r -> bundleId.equals(id(r, BUNDLE_ID))).toList();
        var kept = new HashSet<Long>();
        for (var row : current) {
            var option = id(row, "disability_option_id");
            if (disabilityOptionIds.contains(option)) kept.add(option);
            else tables.remove(OPTIONS, id(row, "id"), setupId);
        }
        disabilityOptionIds.stream().filter(o -> !kept.contains(o)).sorted()
                .forEach(o -> tables.create(OPTIONS, setupId, body("bundleId", bundleId, "disabilityOptionId", o)));
        return bundle(bundleId, w);
    }

    @Override
    @Transactional
    public BundleView setDefaultPlans(Long setupId, Long bundleId, List<DefaultPlansRequest.Plan> plans) {
        scope.row(BUNDLE_TABLE, bundleId);
        var byType = plans.stream().collect(Collectors.groupingBy(DefaultPlansRequest.Plan::benefitTypeCode, Collectors.counting()));
        var repeated = byType.entrySet().stream().filter(e -> e.getValue() > 1).map(Map.Entry::getKey).sorted().toList();
        if (!repeated.isEmpty()) throw ApiException.field("plans", "One default plan per benefit type; repeated: " + repeated);
        var w = scope.ofSetup(setupId);
        var wanted = plans.stream().map(p -> p.benefitTypeCode() + "|" + p.offeringBenefitPlanCode()).collect(Collectors.toSet());
        var current = scope.inEffectOnStart(DEFAULT_TABLE, w).stream().filter(r -> bundleId.equals(id(r, BUNDLE_ID))).toList();
        var kept = new HashSet<String>();
        for (var row : current) {
            var key = text(row, "benefit_type_code") + "|" + text(row, "offering_benefit_plan_code");
            if (wanted.contains(key)) kept.add(key);
            else tables.remove(DEFAULTS, id(row, "id"), setupId);
        }
        plans.stream().filter(p -> !kept.contains(p.benefitTypeCode() + "|" + p.offeringBenefitPlanCode()))
                .forEach(p -> tables.create(DEFAULTS, setupId, body("bundleId", bundleId, "benefitTypeCode", p.benefitTypeCode(),
                        "offeringBenefitPlanCode", p.offeringBenefitPlanCode())));
        return bundle(bundleId, w);
    }

    // ---------- helpers ----------

    private void requireOfBundle(String table, Long id, Long bundleId, String what) {
        if (!bundleId.equals(id(scope.row(table, id), BUNDLE_ID))) {
            throw ApiException.notFound(what + " " + id + " of bundle " + bundleId);
        }
    }
}
