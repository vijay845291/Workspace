package com.trinet.hw.bss.datasetup.repository;

import com.trinet.hw.bss.datasetup.dto.LiveOfferingTile.Counts;
import com.trinet.hw.bss.datasetup.model.CohortPlanYear;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * SQL for the live offering (PRD FR-46): cohort plan years and the counts in effect on their start date. Plans are counted
 * only from the active-plan view, so nothing of a setup in progress is read (BR-06).
 */
@Repository
@RequiredArgsConstructor
public class LiveOfferingRepository {

    private static final String COHORT_PLAN_YEAR = """
            SELECT y.id, y.cohort_id, c.open_enrollment_quarter, y.start_date, y.end_date
            FROM cohort_plan_year y JOIN cohort c ON c.id = y.cohort_id""";

    /** Lowest cohort first, so callers keeping the first row per quarter use the same cohort as the rest of the service. */
    private static final String COHORT_PLAN_YEAR_ORDER = " ORDER BY c.id, y.start_date";

    private static final RowMapper<CohortPlanYear> PLAN_YEAR = (rs, i) -> new CohortPlanYear(rs.getLong(1), rs.getLong(2), rs.getString(3),
            rs.getObject(4, LocalDate.class), rs.getObject(5, LocalDate.class));

    /** Counts for each cohort plan year on its own start date, in one statement (no query per tile). */
    private static final String COUNTS = """
            SELECT y.id,
                   (SELECT COUNT(*) FROM v_offering_benefit_plan_active p
                     WHERE p.open_enrollment_quarter = c.open_enrollment_quarter
                       AND p.effective_date <= y.start_date AND p.end_date >= y.start_date),
                   (SELECT COUNT(DISTINCT p.offering_carrier_id) FROM v_offering_benefit_plan_active p
                     WHERE p.open_enrollment_quarter = c.open_enrollment_quarter
                       AND p.effective_date <= y.start_date AND p.end_date >= y.start_date),
                   (SELECT COUNT(*) FROM cohort_bundle cb
                     WHERE cb.cohort_id = y.cohort_id AND cb.effective_date <= y.start_date AND cb.end_date >= y.start_date),
                   (SELECT COUNT(*) FROM offering_rule_flag f JOIN offering_rule_set s ON s.id = f.offering_rule_set_id
                     WHERE s.cohort_id = y.cohort_id AND f.effective_date <= y.start_date AND f.end_date >= y.start_date)
                 + (SELECT COUNT(*) FROM offering_rule_config f JOIN offering_rule_set s ON s.id = f.offering_rule_set_id
                     WHERE s.cohort_id = y.cohort_id AND f.effective_date <= y.start_date AND f.end_date >= y.start_date)
                 + (SELECT COUNT(*) FROM carrier_rule f JOIN offering_rule_set s ON s.id = f.offering_rule_set_id
                     WHERE s.cohort_id = y.cohort_id AND f.effective_date <= y.start_date AND f.end_date >= y.start_date)
            FROM cohort_plan_year y JOIN cohort c ON c.id = y.cohort_id
            WHERE y.id IN (:ids)""";

    private final NamedParameterJdbcTemplate jdbc;

    public List<CohortPlanYear> cohortPlanYears() {
        return jdbc.query(COHORT_PLAN_YEAR + COHORT_PLAN_YEAR_ORDER, PLAN_YEAR);
    }

    public List<CohortPlanYear> cohortPlanYearsStartingIn(int planYear) {
        return jdbc.query(COHORT_PLAN_YEAR + " WHERE y.start_date >= :from AND y.start_date <= :to" + COHORT_PLAN_YEAR_ORDER,
                Map.of("from", LocalDate.of(planYear, 1, 1), "to", LocalDate.of(planYear, 12, 31)), PLAN_YEAR);
    }

    /** Counts by cohort plan year id. */
    public Map<Long, Counts> counts(Collection<Long> cohortPlanYearIds) {
        if (cohortPlanYearIds.isEmpty()) return Map.of();
        var counts = new HashMap<Long, Counts>();
        jdbc.query(COUNTS, Map.of("ids", cohortPlanYearIds),
                rs -> {
                    counts.put(rs.getLong(1), new Counts(rs.getLong(2), rs.getLong(3), rs.getLong(4), rs.getLong(5)));
                });
        return counts;
    }
}
