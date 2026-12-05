package com.trinet.hw.bss.datasetup.dto.plan;

/** The Phase 03 counts for the tiles and the exit check: new, continuing and going-away plans of a setup. */
public record PlanMappingCounts(NewPlanCounts newPlans, ContinuingPlanCounts continuingPlans, GoingAwayCounts goingAway) {

    /** {@code withoutCarrier}: new plans that still need an offering carrier (blocks Phase 03). */
    public record NewPlanCounts(int total, int withoutCarrier) {}

    /** {@code renamed}: continuing plans that take a new name from the new plan year. */
    public record ContinuingPlanCounts(int total, int renamed) {}

    /** {@code pending}: plans still waiting for a decision (blocks Phase 03). */
    public record GoingAwayCounts(int total, int pending, int confirmed, int kept) {}
}
