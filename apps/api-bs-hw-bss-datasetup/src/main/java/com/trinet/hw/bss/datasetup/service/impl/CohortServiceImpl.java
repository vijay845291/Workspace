package com.trinet.hw.bss.datasetup.service.impl;

import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.body;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.id;
import static com.trinet.hw.bss.datasetup.service.support.ConfigScope.idOf;

import com.trinet.hw.bss.datasetup.dto.config.CohortRequest;
import com.trinet.hw.bss.datasetup.dto.config.CohortView;
import com.trinet.hw.bss.datasetup.dto.config.PlanYearRequest;
import com.trinet.hw.bss.datasetup.exception.ApiException;
import com.trinet.hw.bss.datasetup.model.RowStatus;
import com.trinet.hw.bss.datasetup.service.CohortService;
import com.trinet.hw.bss.datasetup.service.ConfigResourceService;
import com.trinet.hw.bss.datasetup.service.support.ConfigScope;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CohortServiceImpl implements CohortService {

    private static final String COHORTS = "cohorts";
    private static final String PLAN_YEARS = "cohort-plan-years";

    private final ConfigScope scope;
    private final ConfigResourceService tables;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<CohortView> cohorts(Long setupId, String exchange, String quarter, Integer planYear) {
        var w = scope.of(setupId, exchange, quarter, planYear);
        var years = scope.rows("cohort_plan_year", w).stream().collect(Collectors.groupingBy(r -> id(r, "cohort_id")));
        return scope.rows("cohort", w).stream().map(c -> view(c, years.getOrDefault(id(c, "id"), List.of()))).toList();
    }

    @Override
    @Transactional
    public CohortView create(Long setupId, CohortRequest req) {
        return cohort(idOf(tables.create(COHORTS, setupId, body("openEnrollmentQuarter", req.openEnrollmentQuarter()))));
    }

    @Override
    @Transactional
    public CohortView change(Long setupId, Long cohortId, CohortRequest req) {
        tables.change(COHORTS, cohortId, setupId, body("openEnrollmentQuarter", req.openEnrollmentQuarter()));
        return cohort(cohortId);
    }

    @Override
    @Transactional
    public void remove(Long setupId, Long cohortId) {
        tables.remove(COHORTS, cohortId, setupId);
    }

    @Override
    @Transactional
    public CohortView.PlanYear addPlanYear(Long setupId, Long cohortId, PlanYearRequest req) {
        scope.row("cohort", cohortId);
        var id = idOf(tables.create(PLAN_YEARS, setupId, body("cohortId", cohortId, "startDate", req.startDate(), "endDate", req.endDate())));
        return planYear(scope.row("cohort_plan_year", id));
    }

    @Override
    @Transactional
    public CohortView.PlanYear changePlanYear(Long setupId, Long cohortId, Long planYearId, PlanYearRequest req) {
        requireOfCohort(cohortId, planYearId);
        tables.change(PLAN_YEARS, planYearId, setupId, body("startDate", req.startDate(), "endDate", req.endDate()));
        return planYear(scope.row("cohort_plan_year", planYearId));
    }

    @Override
    @Transactional
    public void removePlanYear(Long setupId, Long cohortId, Long planYearId) {
        requireOfCohort(cohortId, planYearId);
        tables.remove(PLAN_YEARS, planYearId, setupId);
    }

    private void requireOfCohort(Long cohortId, Long planYearId) {
        if (!cohortId.equals(id(scope.row("cohort_plan_year", planYearId), "cohort_id"))) {
            throw ApiException.notFound("Plan year " + planYearId + " of cohort " + cohortId);
        }
    }

    private CohortView cohort(long id) {
        return view(scope.row("cohort", id), scope.rowsOfCohort("cohort_plan_year", id, null));
    }

    private CohortView view(Map<String, Object> cohort, List<Map<String, Object>> years) {
        return new CohortView(id(cohort, "id"), (String) cohort.get("open_enrollment_quarter"),
                years.stream().map(this::planYear).sorted(Comparator.comparing(CohortView.PlanYear::startDate)).toList());
    }

    private CohortView.PlanYear planYear(Map<String, Object> row) {
        var start = (LocalDate) row.get("start_date");
        var end = (LocalDate) row.get("end_date");
        return new CohortView.PlanYear(id(row, "id"), start, end, RowStatus.of(start, end, LocalDate.now(clock)));
    }
}
