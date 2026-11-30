package com.trinet.hw.bss.datasetup.dto.plan;

import com.trinet.hw.bss.datasetup.dto.CarrierRef;
import com.trinet.hw.bss.datasetup.dto.PlanRegion;
import com.trinet.hw.bss.datasetup.dto.PlanView;
import com.trinet.hw.bss.datasetup.dto.common.BenefitTypeRef;
import com.trinet.hw.bss.datasetup.model.LoadSummary.SuggestionSource;
import com.trinet.hw.bss.datasetup.model.PlanStatus;
import java.time.LocalDate;
import java.util.List;

/**
 * A plan BPL sends for the first time (FR-10, FR-11, FR-13): what the user completes in Phase 03. {@code carrier} is null
 * until an offering carrier is assigned; {@code carrierSource} says how it was assigned.
 */
public record NewPlanView(String code, String name, BenefitTypeRef benefitType, String situs, String category,
                          Boolean widelyAvailable, Boolean bundleExclusive, String associatedPlanCode, String bplCarrier,
                          CarrierRef carrier, SuggestionSource carrierSource, List<PlanRegion> regions, BasePlan basePlan,
                          PlanStatus status, LocalDate effectiveFrom) {

    /** {@code v} read with the carrier, regions and base mapping. */
    public static NewPlanView of(PlanView v, BenefitTypeRef benefitType) {
        var base = v.baseMapping();
        return new NewPlanView(v.code(), v.name(), benefitType, v.situs(), v.planCategoryCode(), v.widelyAvailable(),
                v.bundleExclusive(), v.associatedPlanCode(), v.bplCarrier(), v.carrier(), v.suggestionSource(),
                v.regions() == null ? List.of() : v.regions(),
                base == null || base.basePlanCode() == null ? null
                        : new BasePlan(base.basePlanCode(), base.basePlanDescription(), base.offeringPlanDescription()),
                v.status(), v.effectiveDate());
    }

    /** The base plan the new plan maps to, with the description of each side of the mapping. */
    public record BasePlan(String code, String description, String offeringPlanDescription) {}
}
