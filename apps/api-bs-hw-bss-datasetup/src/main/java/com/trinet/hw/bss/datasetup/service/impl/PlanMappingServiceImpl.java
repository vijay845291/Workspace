package com.trinet.hw.bss.datasetup.service.impl;

import com.trinet.hw.bss.datasetup.dao.CarrierDao;
import com.trinet.hw.bss.datasetup.dao.PlanDao;
import com.trinet.hw.bss.datasetup.dto.BaseMapping;
import com.trinet.hw.bss.datasetup.dto.BaseMappingChange;
import com.trinet.hw.bss.datasetup.dto.BasePlanUpdate;
import com.trinet.hw.bss.datasetup.dto.PlanChange;
import com.trinet.hw.bss.datasetup.dto.PlanRow;
import com.trinet.hw.bss.datasetup.dto.RowOutcome;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingBulkChange;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingChange;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingRow;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.exception.ErrorCode;
import com.trinet.hw.bss.datasetup.model.AuditAction;
import com.trinet.hw.bss.datasetup.model.AuditChange;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry.Decision;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry.Source;
import com.trinet.hw.bss.datasetup.model.LoadSummary;
import com.trinet.hw.bss.datasetup.model.LoadSummary.Classification;
import com.trinet.hw.bss.datasetup.model.LoadSummary.SuggestionSource;
import com.trinet.hw.bss.datasetup.model.Phase;
import com.trinet.hw.bss.datasetup.security.Actor;
import com.trinet.hw.bss.datasetup.service.AuditService;
import com.trinet.hw.bss.datasetup.service.PlanMappingService;
import com.trinet.hw.bss.datasetup.service.PlanQueryService;
import com.trinet.hw.bss.datasetup.service.WorkflowService;
import com.trinet.hw.bss.datasetup.util.EffectiveDates;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Phase 03 — plan mapping (FR-10..13). Only the setup's NEW plans can be corrected; plan ID, quarter and dates never change.
 * Continuing plans are touched only through their new name (renamed) or a going-away decision.
 */
@Service
@RequiredArgsConstructor
public class PlanMappingServiceImpl implements PlanMappingService {

    private static final Pattern REGION = Pattern.compile("[A-Z0-9]{1,10}");
    private static final int MAX_BASE_PLAN_CODE = 32;
    private static final int MAX_DESCRIPTION = 255;
    /** Line number of the first data row of an uploaded file (line 1 is the header). */
    private static final int FIRST_DATA_LINE = 2;

    private final WorkflowService workflow;
    private final PlanQueryService planQuery;
    private final PlanDao plans;
    private final CarrierDao carriers;
    private final AuditService audit;
    private final Clock clock;

    @Override
    @Transactional
    public PlanMappingRow change(Long setupId, String planCode, PlanMappingChange c) {
        var r = workflow.requireEditable(setupId, Phase.P03);
        if (c.isEmpty()) throw ApiException.field("planCode", "Send at least one field to change");
        requireFits(c, classificationOf(r, planCode), planCode);
        if (c.hasNewPlanFields()) {
            changeNewPlan(r, planCode, c.newPlanChange());
            if (c.baseMapping() != null) changeBaseMapping(r, planCode, c.baseMapping());
        }
        if (c.newName() != null) rename(r, planCode, c.newName().isBlank() ? null : c.newName());
        if (c.goingAway() != null) goingAway(setupId, List.of(planCode), c.goingAway());
        return planQuery.planMapping(setupId, List.of(planCode)).get(0);
    }

    @Override
    @Transactional
    public List<PlanMappingRow> changeMany(Long setupId, PlanMappingBulkChange bulk) {
        var r = workflow.requireEditable(setupId, Phase.P03);
        var c = bulk.changes();
        var codes = bulk.planCodes();
        if (Stream.of(c.name(), c.planCategoryCode(), c.widelyAvailable(), c.bundleExclusive(), c.associatedPlanCode(), c.regions(), c.newName())
                .anyMatch(Objects::nonNull)) {
            throw ApiException.field("changes", "For many plans send only offeringCarrierId, baseMapping or goingAway; other fields change one plan at a time");
        }
        var forNewPlans = c.offeringCarrierId() != null || c.baseMapping() != null;
        if (forNewPlans == (c.goingAway() != null)) {
            throw ApiException.field("changes", "Send either offeringCarrierId and baseMapping (new plans) or goingAway");
        }
        if (forNewPlans) {
            requireNewPlans(r.getLoadSummary(), codes);
            if (c.offeringCarrierId() != null) assignCarrier(r, codes, c.offeringCarrierId());
            var base = c.baseMapping();
            if (base != null) {
                if (isBlank(base.basePlanCode()) || isBlank(base.basePlanDescription())) {
                    throw ApiException.field("changes.baseMapping", "Base plan code and description are required for many plans");
                }
                if (base.offeringPlanDescription() != null) {
                    throw ApiException.field("changes.baseMapping.offeringPlanDescription", "The regional description changes one plan at a time");
                }
                setBasePlans(r, codes.stream()
                        .map(code -> new BasePlanUpdate(code, base.basePlanCode().trim(), base.basePlanDescription().trim())).toList());
            }
        } else {
            goingAway(setupId, codes, c.goingAway());
        }
        return planQuery.planMapping(setupId, codes);
    }

    /** END adds continuing plans to the going-away list; CONFIRM, KEEP and RESET decide entries; REMOVE takes hand-ended plans off. */
    private void goingAway(Long setupId, Collection<String> codes, PlanMappingChange.GoingAwayChange g) {
        switch (g.action()) {
            case END -> addGoingAway(setupId, codes, g.reason());
            case CONFIRM -> decideGoingAway(setupId, codes, Decision.CONFIRMED, g.reason());
            case KEEP -> decideGoingAway(setupId, codes, Decision.KEPT, g.reason());
            case RESET -> decideGoingAway(setupId, codes, Decision.PENDING, null);
            case REMOVE -> codes.forEach(code -> removeManualEntry(setupId, code));
        }
    }

    /** A plan on the going-away list is GOING_AWAY whatever the load said; 404 when the code is not a plan of the setup. */
    private static PlanMappingRow.Classification classificationOf(SetupRequest r, String planCode) {
        if (r.getGoingAwayPlans().stream().anyMatch(e -> e.planCode().equals(planCode))) return PlanMappingRow.Classification.GOING_AWAY;
        var c = r.getLoadSummary() == null ? null : r.getLoadSummary().classification().get(planCode);
        if (c == null) throw ApiException.notFound("Plan " + planCode + " of this setup").with("plans", List.of(planCode));
        return PlanMappingRow.Classification.of(c);
    }

    /** The fields sent must fit the plan's classification; the message names what the plan takes. */
    private static void requireFits(PlanMappingChange c, PlanMappingRow.Classification cls, String planCode) {
        var action = c.goingAway() == null ? null : c.goingAway().action();
        var problem = switch (cls) {
            case NEW -> c.newName() != null || action != null
                    ? "a new plan takes carrier, name, category, flags, associated plan, regions and base plan; newName and goingAway are not for new plans"
                    : null;
            case CONTINUING, RENAMED -> c.hasNewPlanFields()
                    ? "a continuing plan takes only newName or goingAway END"
                    : action != null && action != PlanMappingChange.Action.END ? "a continuing plan can only be ended (goingAway END)" : null;
            case GOING_AWAY -> c.hasNewPlanFields() || c.newName() != null
                    ? "a going-away plan takes only goingAway"
                    : action == PlanMappingChange.Action.END ? "the plan is already going away; use CONFIRM, KEEP, RESET or REMOVE" : null;
        };
        if (problem != null) throw ApiException.field("planCode", planCode + " is " + cls + ": " + problem).with("plans", List.of(planCode));
    }

    /** All or none: codes outside the setup give 404, plans that are not new plans of the setup give 400; both list the plans. */
    private static void requireNewPlans(LoadSummary summary, Collection<String> codes) {
        var unknown = codes.stream().filter(code -> !summary.classification().containsKey(code)).sorted().toList();
        if (!unknown.isEmpty()) {
            throw ApiException.notFound("Plans " + unknown + " of this setup").with("plans", unknown);
        }
        var notNew = codes.stream().filter(code -> summary.classification().get(code) != Classification.NEW).sorted().toList();
        if (!notNew.isEmpty()) {
            throw ApiException.field("planCodes", notNew + " are not new plans of this setup; only new plans can be changed").with("plans", notNew);
        }
    }

    // ---------- NEW plans ----------

    /** FR-11 — every field optional; an empty associatedPlanCode clears the association. */
    private void changeNewPlan(SetupRequest r, String planCode, PlanChange c) {
        var before = newPlan(r, planCode);
        var quarter = r.getOpenEnrollmentQuarter();
        var start = r.getPlanYearStartDate();
        if (c.offeringCarrierId() != null && !c.offeringCarrierId().equals(before.offeringCarrierId())) {
            assignCarrier(r, List.of(planCode), c.offeringCarrierId());
        }
        var name = Optional.ofNullable(c.name()).map(String::trim).orElse(before.name());
        var category = Optional.ofNullable(c.planCategoryCode()).orElse(before.planCategoryCode());
        var assoc = c.associatedPlanCode() == null ? before.associatedPlanCode() : c.associatedPlanCode().isBlank() ? null : c.associatedPlanCode();
        if (assoc != null && !assoc.equals(before.associatedPlanCode())) {
            if (assoc.equals(planCode)) throw ApiException.field("associatedPlanCode", "A plan cannot be associated with itself");
            if (plans.plan(quarter, assoc).isEmpty()) throw ApiException.field("associatedPlanCode", "Plan " + assoc + " does not exist in " + quarter);
        }
        plans.updateNewPlan(planCode, quarter, start, name, category,
                Optional.ofNullable(c.widelyAvailable()).orElse(before.widelyAvailable()),
                Optional.ofNullable(c.bundleExclusive()).orElse(before.bundleExclusive()), assoc);
        if (c.regions() != null) {
            c.regions().forEach(g -> {
                if (g.region() == null || !REGION.matcher(g.region()).matches()) throw ApiException.field("regions", "Region code is 1–10 letters or digits");
            });
            var oldRegions = plans.regionsFrom(planCode, start);
            plans.replaceRegionsFrom(planCode, start, c.regions());
            audit.record(r.getId(), "offering_benefit_plan_regions", planCode, AuditAction.UPDATE, oldRegions, c.regions());
        }
        var after = newPlan(r, planCode);
        audit.record(r.getId(), "offering_benefit_plan", planCode + "|" + quarter, AuditAction.UPDATE, before, after);
    }

    /** FR-10 — all plans must accept the carrier or nothing changes; callers have checked that they are new plans of the setup. */
    private void assignCarrier(SetupRequest r, Collection<String> planCodes, Long carrierId) {
        var summary = r.getLoadSummary().copy();
        var codes = new LinkedHashSet<>(planCodes);
        var allowed = carriers.idsByBplCarrier(codes.stream().map(summary.bplCarrierOf()::get).collect(Collectors.toSet()));
        var rejected = codes.stream()
                .filter(code -> !allowed.getOrDefault(summary.bplCarrierOf().get(code), List.of()).contains(carrierId))
                .toList();
        if (!rejected.isEmpty()) {
            throw new ApiException(ErrorCode.CARRIER_NOT_ALLOWED, "Carrier %d is not mapped to the BPL carrier of %s".formatted(carrierId, rejected))
                    .with("plans", rejected);
        }
        var quarter = r.getOpenEnrollmentQuarter();
        var carrierBefore = new HashMap<String, Long>();
        plans.plans(quarter, codes).forEach(p -> carrierBefore.put(p.code(), p.offeringCarrierId()));
        for (var code : codes) {
            var before = carrierBefore.get(code);
            plans.setCarrier(code, quarter, r.getPlanYearStartDate(), carrierId);
            summary.carrierSuggestion().put(code, SuggestionSource.MANUAL);
            summary.unresolvedPlans().remove(code);
            audit.record(r.getId(), "offering_benefit_plan", code + "|" + quarter, AuditAction.UPDATE,
                    carrier(before), carrier(carrierId));
        }
        r.setLoadSummary(summary);
    }

    // ---------- renamed plans (FR-12) ----------

    /** Corrects the new name of a renamed plan. Setting it back to the current name makes the plan CONTINUING. */
    private void rename(SetupRequest r, String planCode, String newName) {
        var summary = r.getLoadSummary().copy();
        var cls = summary.classification().get(planCode);
        if (cls != Classification.CONTINUING_RENAMED && cls != Classification.CONTINUING) {
            throw ApiException.field("newName", planCode + " is not a continuing plan of this setup");
        }
        var quarter = r.getOpenEnrollmentQuarter();
        var current = plans.plan(quarter, planCode).orElseThrow(() -> ApiException.notFound("Plan " + planCode)).name();
        var name = isBlank(newName) ? current : newName.trim();
        var before = summary.renamedTo().get(planCode);
        if (current.equals(name)) {
            plans.deleteNameFrom(planCode, quarter, r.getPlanYearStartDate());
            summary.renamedTo().remove(planCode);
            summary.classification().put(planCode, Classification.CONTINUING);
        } else {
            plans.setNameFrom(planCode, quarter, r.getPlanYearStartDate(), name);
            summary.renamedTo().put(planCode, name);
            summary.classification().put(planCode, Classification.CONTINUING_RENAMED);
        }
        r.setLoadSummary(summary);
        audit.record(r.getId(), "offering_benefit_plan_name", planCode + "|" + quarter + "|" + r.getPlanYearStartDate(), AuditAction.UPDATE,
                Map.of("name", Objects.toString(before, current)), Map.of("name", name));
    }

    // ---------- base plan mapping (FR-13) ----------

    private void changeBaseMapping(SetupRequest r, String planCode, BaseMappingChange c) {
        var start = r.getPlanYearStartDate();
        var before = plans.baseMappings(List.of(planCode), start).stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("Base mapping of " + planCode));
        var base = Optional.ofNullable(c.basePlanCode()).map(String::trim).orElse(before.basePlanCode());
        plans.updateBaseMapping(planCode, start, base,
                Optional.ofNullable(c.basePlanDescription()).orElse(before.basePlanDescription()),
                Optional.ofNullable(c.offeringPlanDescription()).orElse(before.offeringPlanDescription()));
        var after = plans.baseMappings(List.of(planCode), start).get(0);
        audit.record(r.getId(), "offering_base_benefit_plan_mapping", planCode + "|" + start, AuditAction.UPDATE, before, after);
    }

    /**
     * DD-10 b — CSV lines, one by one: rejected for an unknown or not-new plan, a plan already on an earlier line, or empty
     * or too long values; skipped when nothing changes; otherwise accepted. Accepted lines are saved in one batch.
     */
    @Override
    @Transactional
    public List<RowOutcome> uploadBasePlans(Long setupId, List<BasePlanUpdate> lines) {
        var r = workflow.requireEditable(setupId, Phase.P03);
        var summary = r.getLoadSummary();
        var start = r.getPlanYearStartDate();
        var setupCodeByKey = new HashMap<String, String>();
        summary.classification().keySet().forEach(code -> setupCodeByKey.put(planKey(code), code));
        var current = baseMappingsByPlan(summary.codesOf(Classification.NEW), start);
        var firstIndexOfPlan = new HashMap<String, Integer>();
        var outcomes = new ArrayList<RowOutcome>(lines.size());
        var accepted = new ArrayList<BasePlanUpdate>();
        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            var code = setupCodeByKey.get(planKey(line.planCode()));
            var earlier = code == null ? null : firstIndexOfPlan.putIfAbsent(code, i);
            var outcome = basePlanOutcome(line, code, earlier, summary, current.get(code), start);
            if (outcome == RowOutcome.ACCEPTED) accepted.add(new BasePlanUpdate(code, line.basePlanCode().trim(), line.basePlanDescription().trim()));
            outcomes.add(outcome);
        }
        saveBasePlans(r, accepted, current, AuditAction.UPLOAD);
        return outcomes;
    }

    /** The row rules of the base-mappings upload. {@code earlier} is the index of an earlier line with the same plan. */
    private static RowOutcome basePlanOutcome(BasePlanUpdate line, String code, Integer earlier, LoadSummary summary,
                                              BaseMapping current, LocalDate start) {
        if (line.planCode() == null || line.planCode().isBlank()) return RowOutcome.rejected("plan_code is empty");
        if (code == null) return RowOutcome.rejected("Plan " + line.planCode().trim() + " is not a plan of this setup");
        if (summary.classification().get(code) != Classification.NEW) {
            return RowOutcome.rejected("Plan " + code + " is not a new plan of this setup; only new plans' base plans can be corrected (FR-13)");
        }
        if (earlier != null) return RowOutcome.rejected("Plan " + code + " is already on line " + (earlier + FIRST_DATA_LINE));
        if (isBlank(line.basePlanCode())) return RowOutcome.rejected("base_plan_code is empty");
        if (isBlank(line.basePlanDescription())) return RowOutcome.rejected("base_plan_description is empty");
        var base = line.basePlanCode().trim();
        var description = line.basePlanDescription().trim();
        if (base.length() > MAX_BASE_PLAN_CODE) return RowOutcome.rejected("base_plan_code is longer than " + MAX_BASE_PLAN_CODE + " characters");
        if (description.length() > MAX_DESCRIPTION) {
            return RowOutcome.rejected("base_plan_description is longer than " + MAX_DESCRIPTION + " characters");
        }
        if (current == null || !start.equals(current.effectiveDate())) {
            return RowOutcome.rejected("Plan " + code + " has no base plan mapping that starts on " + start);
        }
        if (base.equals(current.basePlanCode()) && description.equals(current.basePlanDescription())) return RowOutcome.skipped("No change");
        return RowOutcome.ACCEPTED;
    }

    /** Bulk PATCH: every plan's mapping must start on the plan-year start date, or nothing changes. */
    private void setBasePlans(SetupRequest r, List<BasePlanUpdate> updates) {
        var start = r.getPlanYearStartDate();
        var current = baseMappingsByPlan(updates.stream().map(BasePlanUpdate::planCode).toList(), start);
        var missing = updates.stream().map(BasePlanUpdate::planCode)
                .filter(code -> current.get(code) == null || !start.equals(current.get(code).effectiveDate())).sorted().toList();
        if (!missing.isEmpty()) {
            throw ApiException.field("planCodes", missing + " have no base plan mapping that starts on " + start).with("plans", missing);
        }
        saveBasePlans(r, updates, current, AuditAction.UPDATE);
    }

    /** One batched update and one audit entry per plan (before and after); the mapping carrier and plan description stay. */
    private void saveBasePlans(SetupRequest r, List<BasePlanUpdate> updates, Map<String, BaseMapping> current, AuditAction action) {
        var start = r.getPlanYearStartDate();
        plans.updateBasePlans(start, updates);
        audit.recordAll(r.getId(), "offering_base_benefit_plan_mapping", action, updates.stream().map(u -> {
            var before = current.get(u.planCode());
            var after = new BaseMapping(u.basePlanCode(), before.offeringCarrierId(), u.planCode(), u.basePlanDescription(),
                    before.offeringPlanDescription(), before.effectiveDate());
            return new AuditChange(u.planCode() + "|" + start, before, after);
        }).toList());
    }

    private Map<String, BaseMapping> baseMappingsByPlan(Collection<String> planCodes, LocalDate on) {
        return plans.baseMappings(planCodes, on).stream()
                .collect(Collectors.toMap(BaseMapping::offeringPlanCode, Function.identity(), (first, other) -> first));
    }

    /** Plan codes match ignoring case and spaces at either end. */
    private static String planKey(String planCode) {
        return planCode == null ? "" : planCode.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    // ---------- going away (BR-07, FR-12) ----------

    /** Each plan must be an active open-ended plan of the quarter, not a new plan of the setup, and not yet in the list. */
    private void addGoingAway(Long setupId, Collection<String> planCodes, String reason) {
        requireReason(reason);
        var r = workflow.requireEditable(setupId, Phase.P03);
        var summary = r.getLoadSummary().copy();
        var codes = new TreeSet<>(planCodes);
        var openEnded = plans.activePlans(r.getOpenEnrollmentQuarter(), r.dayBeforeStart()).stream()
                .filter(p -> EffectiveDates.OPEN_END.equals(p.endDate())).map(PlanRow::code).collect(Collectors.toSet());
        var invalid = codes.stream().filter(code -> summary.classification().get(code) == Classification.NEW || !openEnded.contains(code)).toList();
        if (!invalid.isEmpty()) {
            throw ApiException.field("planCodes", invalid + " are new plans of this setup or not active open-ended plans of "
                    + r.getOpenEnrollmentQuarter()).with("plans", invalid);
        }
        var listed = r.getGoingAwayPlans().stream().map(GoingAwayEntry::planCode).collect(Collectors.toSet());
        var duplicates = codes.stream().filter(listed::contains).toList();
        if (!duplicates.isEmpty()) {
            throw new ApiException(ErrorCode.DUPLICATE, duplicates + " are already in the going-away list").with("plans", duplicates);
        }
        var by = Actor.current().id();
        var at = LocalDateTime.now(clock);
        var list = new ArrayList<>(r.getGoingAwayPlans());
        var changes = new ArrayList<AuditChange>(codes.size());
        for (var code : codes) {
            var entry = new GoingAwayEntry(code, Source.MANUAL, Decision.CONFIRMED, reason.trim(), by, at);
            list.add(entry);
            summary.classification().put(code, Classification.GOING_AWAY);
            changes.add(new AuditChange(code, null, entry));
        }
        r.setGoingAwayPlans(list);
        r.setLoadSummary(summary);
        audit.recordAll(setupId, "going_away_plans", AuditAction.CREATE, changes);
    }

    /** KEPT needs a reason, PENDING resets the decision. */
    private void decideGoingAway(Long setupId, Collection<String> planCodes, Decision decision, String reason) {
        if (decision == Decision.KEPT) requireReason(reason);
        var r = workflow.requireEditable(setupId, Phase.P03);
        var list = new ArrayList<>(r.getGoingAwayPlans());
        var indexOfPlan = new HashMap<String, Integer>();
        for (int i = 0; i < list.size(); i++) indexOfPlan.put(list.get(i).planCode(), i);
        var unknown = planCodes.stream().filter(code -> !indexOfPlan.containsKey(code)).sorted().toList();
        if (!unknown.isEmpty()) throw ApiException.notFound("Going-away entries " + unknown).with("plans", unknown);
        var reset = decision == Decision.PENDING;
        var by = reset ? null : Actor.current().id();
        var at = reset ? null : LocalDateTime.now(clock);
        var why = reset || isBlank(reason) ? null : reason.trim();
        var changes = new ArrayList<AuditChange>(planCodes.size());
        for (var code : new TreeSet<>(planCodes)) {
            int i = indexOfPlan.get(code);
            var before = list.get(i);
            var after = new GoingAwayEntry(code, before.source(), decision, why, by, at);
            list.set(i, after);
            changes.add(new AuditChange(code, before, after));
        }
        r.setGoingAwayPlans(list);
        audit.recordAll(setupId, "going_away_plans", AuditAction.UPDATE, changes);
    }

    /** Only manual entries can be removed; BPL proposals are decided instead. */
    private void removeManualEntry(Long setupId, String planCode) {
        var r = workflow.requireEditable(setupId, Phase.P03);
        var list = new ArrayList<>(r.getGoingAwayPlans());
        var i = indexOf(list, planCode);
        var removed = list.get(i);
        if (removed.source() != Source.MANUAL) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, "A plan BPL no longer sends cannot be removed; keep it with a reason");
        }
        list.remove(i);
        r.setGoingAwayPlans(list);
        var summary = r.getLoadSummary().copy();
        summary.classification().put(planCode,
                summary.renamedTo().containsKey(planCode) ? Classification.CONTINUING_RENAMED : Classification.CONTINUING);
        r.setLoadSummary(summary);
        audit.record(setupId, "going_away_plans", planCode, AuditAction.DELETE, removed, null);
    }

    // ---------- helpers ----------

    private PlanRow newPlan(SetupRequest r, String planCode) {
        var row = plans.plan(r.getOpenEnrollmentQuarter(), planCode).orElseThrow(() -> ApiException.notFound("Plan " + planCode));
        if (!r.getId().equals(row.setupRequestId())) {
            throw ApiException.field("planCode", planCode + " is not a new plan of this setup; only new plans can be corrected");
        }
        return row;
    }

    private static int indexOf(List<GoingAwayEntry> list, String planCode) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).planCode().equals(planCode)) return i;
        }
        throw ApiException.notFound("Going-away entry " + planCode).with("plans", List.of(planCode));
    }

    private static Map<String, Object> carrier(Long id) {
        var m = new HashMap<String, Object>();
        m.put("offeringCarrierId", id);
        return m;
    }

    private static void requireReason(String reason) {
        if (reason == null || reason.isBlank()) throw new ApiException(ErrorCode.REASON_REQUIRED, "A reason is required");
    }
}
