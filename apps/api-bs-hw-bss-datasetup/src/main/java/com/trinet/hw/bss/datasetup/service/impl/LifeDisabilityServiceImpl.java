package com.trinet.hw.bss.datasetup.service.impl;

import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.body;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.flag;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.from;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.id;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.idOf;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.status;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.text;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.to;

import com.trinet.hw.bss.datasetup.dto.config.DisabilityOptionPlanRequest;
import com.trinet.hw.bss.datasetup.dto.config.DisabilityOptionRequest;
import com.trinet.hw.bss.datasetup.dto.config.DisabilityOptionView;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import com.trinet.hw.bss.datasetup.service.ConfigResourceService;
import com.trinet.hw.bss.datasetup.service.LifeDisabilityService;
import com.trinet.hw.bss.datasetup.service.support.ConfigScope;
import com.trinet.hw.bss.datasetup.service.support.ConfigScope.Window;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LifeDisabilityServiceImpl implements LifeDisabilityService {

    private static final String OPTIONS = "disability-options";
    private static final String PLANS = "disability-option-plans";
    private static final String OPTION_TABLE = "disability_option";
    private static final String PLAN_TABLE = "disability_option_plan";
    private static final String OPTION_ID = "disability_option_id";

    private final ConfigScope scope;
    private final ConfigResourceService tables;

    @Override
    @Transactional(readOnly = true)
    public List<DisabilityOptionView> options(Long setupId, String exchange, String quarter, Integer planYear) {
        var w = scope.of(setupId, exchange, quarter, planYear);
        return views(scope.rows(OPTION_TABLE, w), w);
    }

    @Override
    @Transactional(readOnly = true)
    public DisabilityOptionView option(Long optionId, Long setupId, String exchange, String quarter, Integer planYear) {
        return option(optionId, scope.of(setupId, exchange, quarter, planYear));
    }

    @Override
    @Transactional
    public DisabilityOptionView create(Long setupId, DisabilityOptionRequest req) {
        return option(idOf(tables.create(OPTIONS, setupId, optionBody(req))), scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public DisabilityOptionView change(Long setupId, Long optionId, DisabilityOptionRequest req) {
        tables.change(OPTIONS, optionId, setupId, optionBody(req));
        return option(optionId, scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public void remove(Long setupId, Long optionId) {
        scope.row(OPTION_TABLE, optionId);
        var w = scope.ofSetup(setupId);
        var bundles = scope.inEffectOnStart("bundle_disability_option", w).stream().filter(r -> optionId.equals(id(r, OPTION_ID))).count();
        if (bundles > 0) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "%d bundle(s) offer this option in the new plan year; take it off them first".formatted(bundles));
        }
        tables.remove(OPTIONS, optionId, setupId);
    }

    @Override
    @Transactional
    public DisabilityOptionView.OptionPlan addPlan(Long setupId, Long optionId, DisabilityOptionPlanRequest req) {
        scope.row(OPTION_TABLE, optionId);
        var body = planBody(req);
        body.put("disabilityOptionId", optionId);
        var id = idOf(tables.create(PLANS, setupId, body));
        return planViews(List.of(scope.row(PLAN_TABLE, id)), scope.ofSetup(setupId)).get(0);
    }

    @Override
    @Transactional
    public DisabilityOptionView.OptionPlan changePlan(Long setupId, Long optionId, Long planId, DisabilityOptionPlanRequest req) {
        requireOfOption(planId, optionId);
        tables.change(PLANS, planId, setupId, planBody(req));
        return planViews(List.of(scope.row(PLAN_TABLE, planId)), scope.ofSetup(setupId)).get(0);
    }

    @Override
    @Transactional
    public void removePlan(Long setupId, Long optionId, Long planId) {
        requireOfOption(planId, optionId);
        tables.remove(PLANS, planId, setupId);
    }

    private DisabilityOptionView option(long id, Window w) {
        return views(List.of(scope.row(OPTION_TABLE, id)), w).get(0);
    }

    private List<DisabilityOptionView> views(List<Map<String, Object>> options, Window w) {
        if (options.isEmpty()) return List.of();
        var planRows = scope.rows(PLAN_TABLE, w);
        var byOption = planRows.stream().collect(Collectors.groupingBy(r -> id(r, OPTION_ID)));
        return options.stream()
                .sorted(Comparator.comparing((Map<String, Object> o) -> displaySequence(o), Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(o -> id(o, "id")))
                .map(o -> new DisabilityOptionView(id(o, "id"), text(o, "description"), text(o, "region"), flag(o, "is_standalone"),
                        text(o, "offered_group_type_code"), displaySequence(o), from(o), to(o), status(o, w),
                        planViews(byOption.getOrDefault(id(o, "id"), List.of()), w)))
                .toList();
    }

    private List<DisabilityOptionView.OptionPlan> planViews(List<Map<String, Object>> rows, Window w) {
        var plans = scope.plans(w.quarter(), rows.stream().map(r -> text(r, "offering_benefit_plan_code")).toList());
        var types = scope.benefitTypes();
        return rows.stream().map(r -> new DisabilityOptionView.OptionPlan(id(r, "id"), types.apply(text(r, "benefit_type_code")),
                plans.apply(text(r, "offering_benefit_plan_code")), text(r, "description"), text(r, "short_description"),
                flag(r, "is_employee_paid"), flag(r, "is_primary_plan"), flag(r, "is_tax_free"))).toList();
    }

    private static Long displaySequence(Map<String, Object> row) {
        return id(row, "display_sequence");
    }

    private static Map<String, Object> optionBody(DisabilityOptionRequest req) {
        return body("description", req.description(), "region", req.region(), "isStandalone", req.isStandalone(),
                "offeredGroupTypeCode", req.offeredGroupTypeCode(), "displaySequence", req.displaySequence());
    }

    private static Map<String, Object> planBody(DisabilityOptionPlanRequest req) {
        return body("benefitTypeCode", req.benefitTypeCode(), "offeringBenefitPlanCode", req.offeringBenefitPlanCode(),
                "description", req.description(), "shortDescription", req.shortDescription(), "isEmployeePaid", req.isEmployeePaid(),
                "isPrimaryPlan", req.isPrimaryPlan(), "isTaxFree", req.isTaxFree());
    }

    private void requireOfOption(Long planId, Long optionId) {
        if (!optionId.equals(id(scope.row(PLAN_TABLE, planId), OPTION_ID))) {
            throw ApiException.notFound("Plan " + planId + " of disability option " + optionId);
        }
    }
}
