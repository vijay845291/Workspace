package com.trinet.hw.bss.datasetup.service.support;

import com.trinet.hw.bss.datasetup.dao.BenefitTypeDao;
import com.trinet.hw.bss.datasetup.dao.CarrierDao;
import com.trinet.hw.bss.datasetup.dao.ConfigResourceDao;
import com.trinet.hw.bss.datasetup.dao.PlanDao;
import com.trinet.hw.bss.datasetup.dao.SetupRequestDao;
import com.trinet.hw.bss.datasetup.dto.CarrierRef;
import com.trinet.hw.bss.datasetup.dto.PlanRow;
import com.trinet.hw.bss.datasetup.dto.common.BasePlanRef;
import com.trinet.hw.bss.datasetup.dto.common.BenefitTypeRef;
import com.trinet.hw.bss.datasetup.dto.common.CohortRef;
import com.trinet.hw.bss.datasetup.dto.common.PlanRef;
import com.trinet.hw.bss.datasetup.dto.common.RuleSetRef;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.helper.ConfigResources;
import com.trinet.hw.bss.datasetup.helper.ResourceDef;
import com.trinet.hw.bss.datasetup.model.BenefitType;
import com.trinet.hw.bss.datasetup.model.DataScope;
import com.trinet.hw.bss.datasetup.model.RowStatus;
import com.trinet.hw.bss.datasetup.service.LiveOfferingService;
import com.trinet.hw.bss.datasetup.service.WorkflowService;
import com.trinet.hw.bss.datasetup.util.EffectiveDates;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * What a Phase 04 read looks at, and the names other rows are shown with. A setup sees every row of its cohort on any
 * date, each with its status today; a live quarter sees the rows in effect on its plan-year start date. Every lookup is
 * one read for the whole list.
 */
@Component
@RequiredArgsConstructor
public class ConfigScope {

    /** A cohort id that matches no row, for a setup whose quarter has no cohort yet. */
    private static final long NO_COHORT = -1L;

    private final WorkflowService workflow;
    private final SetupRequestDao setups;
    private final LiveOfferingService offerings;
    private final ConfigResourceDao rows;
    private final CarrierDao carriers;
    private final BenefitTypeDao benefitTypes;
    private final PlanDao plans;
    private final Clock clock;

    /**
     * {@code on} null: rows of every date; otherwise only rows in effect that day. {@code planYearStart} is the date
     * names and whole-set changes are read on.
     */
    public record Window(long cohortId, String quarter, LocalDate on, LocalDate planYearStart, LocalDate today) {}

    public Window of(Long setupId, String exchange, String quarter, Integer planYear) {
        var scope = DataScope.of(setupId, exchange, quarter, planYear);
        if (scope instanceof DataScope.Setup s) return ofSetup(s.setupRequestId());
        if (scope instanceof DataScope.LiveQuarter q) {
            var py = offerings.requireLive(q.exchange(), q.quarter(), q.planYear());
            return new Window(py.cohortId(), q.quarter(), py.startDate(), py.startDate(), LocalDate.now(clock));
        }
        throw ApiException.field("setupId", "Give setupId, or exchange, quarter and planYear");
    }

    public Window ofSetup(Long setupId) {
        var r = workflow.get(setupId);
        return new Window(setups.cohortIdOf(r.getOpenEnrollmentQuarter()).orElse(NO_COHORT), r.getOpenEnrollmentQuarter(), null,
                r.getPlanYearStartDate(), LocalDate.now(clock));
    }

    /** The rows of a table in the window, by id. */
    public List<Map<String, Object>> rows(String table, Window w) {
        return rows.listForCohort(def(table), w.cohortId(), w.on());
    }

    /** The rows of a table that belong to one cohort; {@code on} as in {@link Window}. */
    public List<Map<String, Object>> rowsOfCohort(String table, long cohortId, LocalDate on) {
        return rows.listForCohort(def(table), cohortId, on);
    }

    /** The rows of a table in effect on the window's plan-year start date (whole-set changes compare against these). */
    public List<Map<String, Object>> inEffectOnStart(String table, Window w) {
        return rows.listForCohort(def(table), w.cohortId(), w.planYearStart());
    }

    public Map<String, Object> row(String table, Long id) {
        var def = def(table);
        return rows.find(def, id).orElseThrow(() -> ApiException.notFound(def.path() + " " + id));
    }

    // ---------- names of referenced rows ----------

    public Map<Long, CarrierRef> carriers(Collection<Long> ids, LocalDate on) {
        return carriers.refsOn(ids.stream().filter(Objects::nonNull).collect(Collectors.toSet()), on);
    }

    /** Code and name of every benefit type; an unknown code keeps a null name. */
    public Function<String, BenefitTypeRef> benefitTypes() {
        var names = benefitTypes.findAll().stream().collect(Collectors.toMap(BenefitType::code, BenefitType::name));
        return code -> code == null ? null : new BenefitTypeRef(code, names.get(code));
    }

    /** Plan code and its name in {@code quarter}. */
    public Function<String, PlanRef> plans(String quarter, Collection<String> codes) {
        var names = plans.plans(quarter, codes.stream().filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(PlanRow::code, PlanRow::name, (first, other) -> first));
        return code -> code == null ? null : new PlanRef(code, names.get(code));
    }

    /** Base plan code and its description in the mapping on {@code on}. */
    public Function<String, BasePlanRef> basePlans(Collection<String> codes, LocalDate on) {
        var descriptions = plans.basePlanDescriptions(codes.stream().filter(Objects::nonNull).collect(Collectors.toSet()), on);
        return code -> code == null ? null : new BasePlanRef(code, descriptions.get(code));
    }

    /** Every cohort with its quarter, by id. */
    public Map<Long, CohortRef> cohorts() {
        return rows.list(def("cohort"), null).stream()
                .collect(Collectors.toMap(r -> id(r, "id"), r -> new CohortRef(id(r, "id"), (String) r.get("open_enrollment_quarter"))));
    }

    /** Every rule set, named by its cohort quarter, by id. */
    public Map<Long, RuleSetRef> ruleSets(Window w) {
        var cohorts = cohorts();
        return rows.listForCohort(def("offering_rule_set"), w.cohortId(), null).stream().collect(Collectors.toMap(r -> id(r, "id"), r -> {
            var cohort = cohorts.get(id(r, "cohort_id"));
            return new RuleSetRef(id(r, "id"), cohort == null ? null : cohort.quarter());
        }));
    }

    // ---------- request bodies and column values ----------

    /** A write body from key / value pairs; a null value is left out, so it is not changed. */
    public static Map<String, Object> body(Object... keysAndValues) {
        var out = new LinkedHashMap<String, Object>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            if (keysAndValues[i + 1] != null) out.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return out;
    }

    /** The id of a row the write engine returned. */
    public static long idOf(Map<String, Object> written) {
        return ((Number) written.get("id")).longValue();
    }

    public static Long id(Map<String, Object> row, String column) {
        var v = row.get(column);
        return v == null ? null : ((Number) v).longValue();
    }

    public static String text(Map<String, Object> row, String column) {
        return (String) row.get(column);
    }

    public static Boolean flag(Map<String, Object> row, String column) {
        var v = row.get(column);
        return v == null ? null : v instanceof Boolean b ? b : ((Number) v).intValue() != 0;
    }

    public static Integer integer(Map<String, Object> row, String column) {
        var v = row.get(column);
        return v == null ? null : ((Number) v).intValue();
    }

    public static LocalDate from(Map<String, Object> row) {
        return (LocalDate) row.get("effective_date");
    }

    /** Null for an open-ended row. */
    public static LocalDate to(Map<String, Object> row) {
        return EffectiveDates.endOrNull((LocalDate) row.get("end_date"));
    }

    public static RowStatus status(Map<String, Object> row, Window w) {
        return RowStatus.of((LocalDate) row.get("effective_date"), (LocalDate) row.get("end_date"), w.today());
    }

    private static ResourceDef def(String table) {
        return ConfigResources.byTable(table).orElseThrow();
    }
}
