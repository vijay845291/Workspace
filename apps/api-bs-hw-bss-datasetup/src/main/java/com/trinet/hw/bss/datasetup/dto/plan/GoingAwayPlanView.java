package com.trinet.hw.bss.datasetup.dto.plan;

import com.trinet.hw.bss.datasetup.dto.CarrierRef;
import com.trinet.hw.bss.datasetup.dto.PlanView;
import com.trinet.hw.bss.datasetup.dto.common.BenefitTypeRef;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry.Decision;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry.Source;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A plan in the going-away list (FR-12, BR-07): BPL no longer sends it ({@code source} MISSING_FROM_BPL) or a user ended
 * it (MANUAL). A CONFIRMED plan ends on {@code endsOn}, the last day of the current plan year; a KEPT plan continues.
 */
public record GoingAwayPlanView(String code, String name, BenefitTypeRef benefitType, CarrierRef carrier, Source source,
                                Decision decision, String reason, String decidedBy, LocalDateTime decidedAt, LocalDate endsOn) {

    /** {@code plan} may be null when the plan row is gone; the entry is still listed. */
    public static GoingAwayPlanView of(GoingAwayEntry e, PlanView plan, BenefitTypeRef benefitType, LocalDate lastDayOfCurrentYear) {
        return new GoingAwayPlanView(e.planCode(), plan == null ? null : plan.name(), benefitType, plan == null ? null : plan.carrier(),
                e.source(), e.decision(), e.reason(), e.decidedBy(), e.decidedAt(),
                e.decision() == Decision.CONFIRMED ? lastDayOfCurrentYear : null);
    }
}
