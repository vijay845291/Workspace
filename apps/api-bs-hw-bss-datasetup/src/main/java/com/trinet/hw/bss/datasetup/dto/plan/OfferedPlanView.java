package com.trinet.hw.bss.datasetup.dto.plan;

import com.trinet.hw.bss.datasetup.dto.CarrierRef;
import com.trinet.hw.bss.datasetup.dto.PlanRegion;
import com.trinet.hw.bss.datasetup.dto.PlanView;
import com.trinet.hw.bss.datasetup.dto.common.BasePlanRef;
import com.trinet.hw.bss.datasetup.dto.common.BenefitTypeRef;
import com.trinet.hw.bss.datasetup.util.EffectiveDates;
import java.time.LocalDate;
import java.util.List;

/**
 * An active plan of a quarter (FR-30, FR-46): the read-only Plans screen and downstream services such as the transactional
 * system. {@code regions} are the regions the plan is offered in and {@code basePlan} the base plan it maps to, both as in
 * effect on the date read. {@code effectiveTo} null means open-ended.
 */
public record OfferedPlanView(String code, String quarter, String name, BenefitTypeRef benefitType, CarrierRef carrier,
                              String situs, String category, Boolean widelyAvailable, Boolean bundleExclusive,
                              String associatedPlanCode, LocalDate effectiveFrom, LocalDate effectiveTo,
                              List<PlanRegion> regions, BasePlanRef basePlan) {

    /** {@code v} read with the carrier, regions and base mapping. */
    public static OfferedPlanView of(PlanView v, BenefitTypeRef benefitType) {
        var base = v.baseMapping();
        return new OfferedPlanView(v.code(), v.openEnrollmentQuarter(), v.name(), benefitType, v.carrier(), v.situs(),
                v.planCategoryCode(), v.widelyAvailable(), v.bundleExclusive(), v.associatedPlanCode(), v.effectiveDate(),
                EffectiveDates.endOrNull(v.endDate()), v.regions() == null ? List.of() : v.regions(),
                base == null || base.basePlanCode() == null ? null : new BasePlanRef(base.basePlanCode(), base.basePlanDescription()));
    }
}
