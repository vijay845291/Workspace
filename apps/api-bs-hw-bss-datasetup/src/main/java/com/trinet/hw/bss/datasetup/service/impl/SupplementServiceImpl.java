package com.trinet.hw.bss.datasetup.service.impl;

import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.from;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.id;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.idOf;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.integer;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.status;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.text;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.to;

import com.trinet.hw.bss.datasetup.dto.config.SupplementRequest;
import com.trinet.hw.bss.datasetup.dto.config.SupplementView;
import com.trinet.hw.bss.datasetup.dto.config.SupplementView.SupplementType;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.service.ConfigResourceService;
import com.trinet.hw.bss.datasetup.service.SupplementService;
import com.trinet.hw.bss.datasetup.service.support.ConfigScope;
import com.trinet.hw.bss.datasetup.service.support.ConfigScope.Window;
import java.util.ArrayList;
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

    @Override
    @Transactional(readOnly = true)
    public List<SupplementView> supplements(Long setupId, String exchange, String quarter, Integer planYear, Long ruleSetId,
                                            SupplementType type) {
        var w = scope.of(setupId, exchange, quarter, planYear);
        var all = new ArrayList<SupplementView>();
        if (type == null || type == SupplementType.EXCESS) all.addAll(excessViews(ofRuleSet(scope.rows(EXCESS_TABLE, w), ruleSetId), w));
        if (type == null || type == SupplementType.VOLUNTARY) all.addAll(voluntaryViews(ofRuleSet(scope.rows(VOLUNTARY_TABLE, w), ruleSetId), w));
        return all;
    }

    @Override
    @Transactional
    public SupplementView create(Long setupId, SupplementRequest req) {
        if (req.type() == null) throw ApiException.field("type", "Type is required: EXCESS or VOLUNTARY");
        requireFits(req.type(), req);
        return view(req.type(), idOf(tables.create(path(req.type()), setupId, body(req.type(), req))), scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public SupplementView change(Long setupId, SupplementType type, Long supplementId, SupplementRequest req) {
        if (req.type() != null && req.type() != type) throw ApiException.field("type", "The type in the body must match the type of the supplement");
        requireFits(type, req);
        return view(type, idOf(tables.change(path(type), supplementId, setupId, body(type, req))), scope.ofSetup(setupId));
    }

    @Override
    @Transactional
    public void remove(Long setupId, SupplementType type, Long supplementId) {
        tables.remove(path(type), supplementId, setupId);
    }

    /** code is for excess options only; benefit type and display order for voluntary plan types only. */
    private static void requireFits(SupplementType type, SupplementRequest req) {
        if (type == SupplementType.EXCESS && (req.benefitTypeCode() != null || req.displayOrder() != null)) {
            throw ApiException.field("type", "An EXCESS supplement takes code and description; benefitTypeCode and displayOrder are for VOLUNTARY");
        }
        if (type == SupplementType.VOLUNTARY && req.code() != null) {
            throw ApiException.field("type", "A VOLUNTARY supplement takes benefitTypeCode, description and displayOrder; code is for EXCESS");
        }
    }

    private static String path(SupplementType type) {
        return type == SupplementType.EXCESS ? EXCESS : VOLUNTARY;
    }

    private static Map<String, Object> body(SupplementType type, SupplementRequest req) {
        return type == SupplementType.EXCESS
                ? ConfigScope.body("offeringRuleSetId", req.offeringRuleSetId(), "optionCode", req.code(), "excessOptionDescription", req.description())
                : ConfigScope.body("offeringRuleSetId", req.offeringRuleSetId(), "benefitTypeCode", req.benefitTypeCode(),
                        "description", req.description(), "displayOrder", req.displayOrder());
    }

    private SupplementView view(SupplementType type, long id, Window w) {
        return type == SupplementType.EXCESS
                ? excessViews(List.of(scope.row(EXCESS_TABLE, id)), w).get(0)
                : voluntaryViews(List.of(scope.row(VOLUNTARY_TABLE, id)), w).get(0);
    }

    private static List<Map<String, Object>> ofRuleSet(List<Map<String, Object>> rows, Long ruleSetId) {
        return rows.stream().filter(r -> ruleSetId == null || ruleSetId.equals(id(r, RULE_SET_ID))).toList();
    }

    private List<SupplementView> excessViews(List<Map<String, Object>> rows, Window w) {
        if (rows.isEmpty()) return List.of();
        var ruleSets = scope.ruleSets(w);
        return rows.stream().map(r -> new SupplementView(id(r, "id"), SupplementType.EXCESS, ruleSets.get(id(r, RULE_SET_ID)),
                text(r, "option_code"), null, text(r, "excess_option_description"), null, from(r), to(r), status(r, w))).toList();
    }

    private List<SupplementView> voluntaryViews(List<Map<String, Object>> rows, Window w) {
        if (rows.isEmpty()) return List.of();
        var ruleSets = scope.ruleSets(w);
        var types = scope.benefitTypes();
        return rows.stream().map(r -> new SupplementView(id(r, "id"), SupplementType.VOLUNTARY, ruleSets.get(id(r, RULE_SET_ID)), null,
                        types.apply(text(r, "benefit_type_code")), text(r, "description"), integer(r, "display_order"), from(r), to(r), status(r, w)))
                .sorted(Comparator.comparing(SupplementView::displayOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(SupplementView::id))
                .toList();
    }
}
