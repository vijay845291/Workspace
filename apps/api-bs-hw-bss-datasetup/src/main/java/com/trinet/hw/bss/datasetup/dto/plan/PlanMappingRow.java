package com.trinet.hw.bss.datasetup.dto.plan;

import com.trinet.hw.bss.datasetup.dto.CarrierRef;
import com.trinet.hw.bss.datasetup.dto.NameRow;
import com.trinet.hw.bss.datasetup.dto.PlanRegion;
import com.trinet.hw.bss.datasetup.dto.PlanView;
import com.trinet.hw.bss.datasetup.dto.common.BenefitTypeRef;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry.Decision;
import com.trinet.hw.bss.datasetup.model.GoingAwayEntry.Source;
import com.trinet.hw.bss.datasetup.model.LoadSummary;
import com.trinet.hw.bss.datasetup.model.LoadSummary.SuggestionSource;
import com.trinet.hw.bss.datasetup.model.PlanStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * One plan of a setup in Phase 03 (FR-10 to FR-13), whatever its classification. The fields every plan has come first; the
 * section that fits the classification is filled: {@code newPlan} for NEW, {@code continuing} for CONTINUING and RENAMED,
 * {@code goingAway} for GOING_AWAY.
 */
public record PlanMappingRow(String code, String name, Classification classification, BenefitTypeRef benefitType, String situs,
                             String bplCarrier, CarrierRef carrier, PlanStatus status, LocalDate effectiveFrom,
                             LocalDate effectiveTo, NewPlanDetails newPlan, ContinuingDetails continuing,
                             GoingAwayDetails goingAway) {

    /** Classification from the BPL load (BR-05); a plan ended by hand moves from CONTINUING or RENAMED to GOING_AWAY. */
    public enum Classification {
        NEW, CONTINUING, RENAMED, GOING_AWAY;

        public static Classification of(LoadSummary.Classification c) {
            return switch (c) {
                case NEW -> NEW;
                case CONTINUING -> CONTINUING;
                case CONTINUING_RENAMED -> RENAMED;
                case GOING_AWAY -> GOING_AWAY;
            };
        }
    }

    /** What the user completes for a new plan; {@code carrierSource} says how the carrier was assigned. */
    public record NewPlanDetails(String category, Boolean widelyAvailable, Boolean bundleExclusive, String associatedPlanCode,
                                 SuggestionSource carrierSource, List<PlanRegion> regions, BasePlanMapping basePlan) {}

    /** The base plan a new plan maps to, with the description of each side of the mapping. */
    public record BasePlanMapping(String code, String description, String offeringPlanDescription) {}

    /**
     * {@code newName}: the name from the new plan year when BPL renamed the plan. {@code previousBplCarrier}: set when BPL
     * now sends the plan under another BPL carrier (BR-15). {@code nameHistory}: only when one plan is read.
     */
    public record ContinuingDetails(String newName, String previousBplCarrier, List<NameRow> nameHistory) {}

    /** A CONFIRMED plan ends on {@code endsOn}, the last day of the current plan year (BR-07). */
    public record GoingAwayDetails(Source source, Decision decision, String reason, String decidedBy, LocalDateTime decidedAt,
                                   LocalDate endsOn) {}

    /** {@code v} read with carrier, regions and base mapping; {@code entry} only for a going-away plan. */
    public static PlanMappingRow of(PlanView v, Classification c, BenefitTypeRef benefitType, LocalDate effectiveTo,
                                    GoingAwayEntry entry, LocalDate lastDayOfCurrentYear) {
        NewPlanDetails newPlan = null;
        ContinuingDetails continuing = null;
        GoingAwayDetails goingAway = null;
        switch (c) {
            case NEW -> {
                var base = v.baseMapping();
                newPlan = new NewPlanDetails(v.planCategoryCode(), v.widelyAvailable(), v.bundleExclusive(), v.associatedPlanCode(),
                        v.suggestionSource(), v.regions() == null ? List.of() : v.regions(),
                        base == null || base.basePlanCode() == null ? null
                                : new BasePlanMapping(base.basePlanCode(), base.basePlanDescription(), base.offeringPlanDescription()));
            }
            case CONTINUING, RENAMED -> continuing = new ContinuingDetails(v.newName(), v.previousBplCarrier(), v.nameHistory());
            case GOING_AWAY -> {
                if (entry != null) {
                    goingAway = new GoingAwayDetails(entry.source(), entry.decision(), entry.reason(), entry.decidedBy(), entry.decidedAt(),
                            entry.decision() == Decision.CONFIRMED ? lastDayOfCurrentYear : null);
                }
            }
        }
        return new PlanMappingRow(v.code(), v.name(), c, benefitType, v.situs(), v.bplCarrier(), v.carrier(), v.status(),
                v.effectiveDate(), effectiveTo, newPlan, continuing, goingAway);
    }
}
