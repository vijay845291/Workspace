package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.BasePlanUpdate;
import com.trinet.hw.bss.datasetup.dto.PlanBulkChange;
import com.trinet.hw.bss.datasetup.dto.PlanChange;
import com.trinet.hw.bss.datasetup.dto.RowOutcome;
import com.trinet.hw.bss.datasetup.dto.plan.ContinuingPlanView;
import com.trinet.hw.bss.datasetup.dto.plan.GoingAwayPlanView;
import com.trinet.hw.bss.datasetup.dto.plan.NewPlanView;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry.Decision;
import java.util.Collection;
import java.util.List;

/** Phase 03: completing new plans (FR-10, FR-11, FR-13), renaming continuing plans and the going-away list (FR-12, BR-07). */
public interface PlanMappingService {

    /** Carrier, attributes, regions and base mapping of one new plan; 400 when the plan is not a new plan of the setup. */
    NewPlanView changeNewPlan(Long setupId, String planCode, PlanChange change);

    /**
     * The same carrier and/or base plan for several new plans, all or none: plans not in the setup give 404, plans that
     * are not new give 400, and a carrier not mapped to every plan's BPL carrier gives 400 carrier-not-allowed.
     */
    List<NewPlanView> changeNewPlans(Long setupId, PlanBulkChange change);

    /** The name a continuing plan takes from the new plan year; null or its current name removes the rename. */
    ContinuingPlanView rename(Long setupId, String planCode, String newName);

    /** Ends active open-ended plans by hand (reason required); they join the going-away list as CONFIRMED. */
    List<GoingAwayPlanView> endPlans(Long setupId, Collection<String> planCodes, String reason);

    /** CONFIRMED, KEPT (reason required) or PENDING for entries of the going-away list, all or none. */
    List<GoingAwayPlanView> decide(Long setupId, Collection<String> planCodes, Decision decision, String reason);

    /** Takes a plan a user ended by hand off the list again; plans BPL no longer sends are decided instead (409). */
    void removeGoingAway(Long setupId, String planCode);

    /**
     * Base plan corrections from a CSV file (FR-13, DD-10 b), one outcome per line in order. Lines are matched to the
     * setup's new plans ignoring case and outer spaces; accepted lines are saved even when others are rejected.
     */
    List<RowOutcome> uploadBasePlans(Long setupId, List<BasePlanUpdate> lines);
}
