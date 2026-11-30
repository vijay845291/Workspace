package com.trinet.hw.bss.datasetup.service.impl;

import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.body;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.from;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.id;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.idOf;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.integer;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.status;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.text;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.to;

import com.trinet.hw.bss.datasetup.dto.config.ExcessOptionRequest;
import com.trinet.hw.bss.datasetup.dto.config.ExcessOptionView;
import com.trinet.hw.bss.datasetup.dto.config.VoluntaryPlanTypeRequest;
import com.trinet.hw.bss.datasetup.dto.config.VoluntaryPlanTypeView;
import com.trinet.hw.bss.datasetup.service.ConfigResourceService;
import com.trinet.hw.bss.datasetup.service.SupplementService;
import com.trinet.hw.bss.datasetup.service.support.ConfigScope;
import com.trinet.hw.bss.datasetup.service.support.ConfigScope.Window;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SupplementServiceImpl implements SupplementService {

    private static final String EXCESS = "excess-options";
    private static final String VOLUNTARY = "voluntary-plan-types";
    private static final String EXCESS_TABLE = "benefit_supplement_excess_option";
    private static final String VOLUNTARY_TABLE = "benefit_supplement_voluntary_plan_type";
    private static final String RULE_SET_ID = "offering_rule_set_id";

    private final ConfigScope scope;
    private final ConfigResourceService tables;

    // ---------- excess options ----------

    @Override
    @Transactional(readOnly = true)
    public List<ExcessOptionView> excessOptions(Long setupId, String exchange, String quarter, Integer planYear, Long ruleSetId) {
        var w = scope.of(setupId, exchange, quarter, planYear);
        return excessViews(scope.rows(EXCESS_TABLE, w).stream().filter(r -> ruleSetId == null || ruleSetId.equals(id(r, RULE_SET_ID))).toList(), w);
    }

    @Override
    @Transactional
    public ExcessOptionView createExcessOption(Long setupId, ExcessOptionRequest req) {
        return excess(idOf(tables.create(EXCESS, setupId, excessBody(req))), scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public ExcessOptionView changeExcessOption(Long setupId, Long optionId, ExcessOptionRequest req) {
        return excess(idOf(tables.change(EXCESS, optionId, setupId, excessBody(req))), scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public void removeExcessOption(Long setupId, Long optionId) {
        tables.remove(EXCESS, optionId, setupId);
    }

    private ExcessOptionView excess(long id, Window w) {
        return excessViews(List.of(scope.row(EXCESS_TABLE, id)), w).get(0);
    }

    private List<ExcessOptionView> excessViews(List<Map<String, Object>> rows, Window w) {
        if (rows.isEmpty()) return List.of();
        var ruleSets = scope.ruleSets(w);
        return rows.stream().map(r -> new ExcessOptionView(id(r, "id"), ruleSets.get(id(r, RULE_SET_ID)), text(r, "option_code"),
                text(r, "excess_option_description"), from(r), to(r), status(r, w))).toList();
    }

    private static Map<String, Object> excessBody(ExcessOptionRequest req) {
        return body("offeringRuleSetId", req.offeringRuleSetId(), "optionCode", req.optionCode(),
                "excessOptionDescription", req.excessOptionDescription());
    }

    // ---------- voluntary plan types ----------

    @Override
    @Transactional(readOnly = true)
    public List<VoluntaryPlanTypeView> voluntaryPlanTypes(Long setupId, String exchange, String quarter, Integer planYear, Long ruleSetId) {
        var w = scope.of(setupId, exchange, quarter, planYear);
        return voluntaryViews(scope.rows(VOLUNTARY_TABLE, w).stream().filter(r -> ruleSetId == null || ruleSetId.equals(id(r, RULE_SET_ID))).toList(), w);
    }

    @Override
    @Transactional
    public VoluntaryPlanTypeView createVoluntaryPlanType(Long setupId, VoluntaryPlanTypeRequest req) {
        return voluntary(idOf(tables.create(VOLUNTARY, setupId, voluntaryBody(req))), scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public VoluntaryPlanTypeView changeVoluntaryPlanType(Long setupId, Long typeId, VoluntaryPlanTypeRequest req) {
        return voluntary(idOf(tables.change(VOLUNTARY, typeId, setupId, voluntaryBody(req))), scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public void removeVoluntaryPlanType(Long setupId, Long typeId) {
        tables.remove(VOLUNTARY, typeId, setupId);
    }

    private VoluntaryPlanTypeView voluntary(long id, Window w) {
        return voluntaryViews(List.of(scope.row(VOLUNTARY_TABLE, id)), w).get(0);
    }

    private List<VoluntaryPlanTypeView> voluntaryViews(List<Map<String, Object>> rows, Window w) {
        if (rows.isEmpty()) return List.of();
        var ruleSets = scope.ruleSets(w);
        var types = scope.benefitTypes();
        return rows.stream().map(r -> new VoluntaryPlanTypeView(id(r, "id"), ruleSets.get(id(r, RULE_SET_ID)),
                        types.apply(text(r, "benefit_type_code")), text(r, "description"), integer(r, "display_order"), from(r), to(r), status(r, w)))
                .sorted(Comparator.comparing(VoluntaryPlanTypeView::displayOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(VoluntaryPlanTypeView::id))
                .toList();
    }

    private static Map<String, Object> voluntaryBody(VoluntaryPlanTypeRequest req) {
        return body("offeringRuleSetId", req.offeringRuleSetId(), "benefitTypeCode", req.benefitTypeCode(),
                "description", req.description(), "displayOrder", req.displayOrder());
    }
}
