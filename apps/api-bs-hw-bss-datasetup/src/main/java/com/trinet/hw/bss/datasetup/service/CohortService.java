package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.config.CohortRequest;
import com.trinet.hw.bss.datasetup.dto.config.CohortView;
import com.trinet.hw.bss.datasetup.dto.config.PlanYearRequest;
import java.util.List;

/**
 * Phase 04, FR-16: cohorts and their plan years. Reads take a setup (its cohort, every plan year) or a live quarter (the
 * plan year in effect); writes take the setup they belong to and are audited against it.
 */
public interface CohortService {

    List<CohortView> cohorts(Long setupId, String exchange, String quarter, Integer planYear);

    CohortView create(Long setupId, CohortRequest req);

    CohortView change(Long setupId, Long cohortId, CohortRequest req);

    /** Only a cohort nothing refers to. */
    void remove(Long setupId, Long cohortId);

    CohortView.PlanYear addPlanYear(Long setupId, Long cohortId, PlanYearRequest req);

    CohortView.PlanYear changePlanYear(Long setupId, Long cohortId, Long planYearId, PlanYearRequest req);

    void removePlanYear(Long setupId, Long cohortId, Long planYearId);
}
