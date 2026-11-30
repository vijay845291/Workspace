package com.trinet.hw.bss.datasetup.dao;

import com.trinet.hw.bss.datasetup.dto.LiveOfferingTile.Counts;
import com.trinet.hw.bss.datasetup.model.CohortPlanYear;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Read model of the live offering (PRD FR-46): cohort plan years and what is in effect on their start date. */
public interface LiveOfferingDao {

    /** Every cohort plan year, lowest cohort first. */
    List<CohortPlanYear> cohortPlanYears();

    /** Cohort plan years that start in {@code planYear}, lowest cohort first. */
    List<CohortPlanYear> cohortPlanYearsStartingIn(int planYear);

    /** Counts in effect on each cohort plan year's start date, by cohort plan year id. */
    Map<Long, Counts> counts(Collection<Long> cohortPlanYearIds);
}
