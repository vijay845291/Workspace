package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.plan.ContinuingPlanView;
import com.trinet.hw.bss.datasetup.dto.plan.GoingAwayPlanView;
import com.trinet.hw.bss.datasetup.dto.plan.NewPlanView;
import com.trinet.hw.bss.datasetup.dto.plan.OfferedPlanView;
import com.trinet.hw.bss.datasetup.dto.plan.PlanMappingSummary;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry.Decision;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Plan reads. Phase 03 (FR-10 to FR-13): the new, continuing and going-away plans of a setup, on its plan-year start date.
 * Read-only screens (FR-46): the plans of a live quarter on its plan-year start date. Downstream services (FR-30): the
 * active plans of a quarter on a date. Lists are sorted by {@code code} or {@code name}; {@code search} matches either.
 */
public interface PlanQueryService {

    PlanMappingSummary summary(Long setupId);

    /** {@code withoutCarrier} true: only plans that still need an offering carrier. */
    Page<NewPlanView> newPlans(Long setupId, String search, boolean withoutCarrier, Pageable pageable);

    /** The given new plans, by code; 404 when one is not a new plan of the setup. */
    List<NewPlanView> newPlans(Long setupId, Collection<String> codes);

    /** {@code renamed} true: only plans that take a new name. */
    Page<ContinuingPlanView> continuingPlans(Long setupId, String search, boolean renamed, Pageable pageable);

    /** One continuing plan with its name history; 404 when it is not a continuing plan of the setup. */
    ContinuingPlanView continuingPlan(Long setupId, String code);

    /** {@code decision} null: every entry. */
    Page<GoingAwayPlanView> goingAwayPlans(Long setupId, Decision decision, String search, Pageable pageable);

    /** The given entries of the going-away list, by code. */
    List<GoingAwayPlanView> goingAwayPlans(Long setupId, Collection<String> codes);

    /** 404 unless the quarter is LIVE in the plan year. */
    Page<OfferedPlanView> livePlans(String exchange, String quarter, int planYear, String search, Pageable pageable);

    OfferedPlanView livePlan(String exchange, String quarter, int planYear, String code);

    /** Active plans of a quarter on {@code asOf} (default today); the only plan read service accounts may use. */
    Page<OfferedPlanView> activePlans(String quarter, LocalDate asOf, String search, Pageable pageable);
}
