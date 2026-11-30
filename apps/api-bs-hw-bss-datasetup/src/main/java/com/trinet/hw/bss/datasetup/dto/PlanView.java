package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.model.LoadSummary.Classification;
import com.trinet.hw.bss.datasetup.model.LoadSummary.SuggestionSource;
import com.trinet.hw.bss.datasetup.model.PlanStatus;
import java.time.LocalDate;
import java.util.List;

/**
 * One shape for every plan list (API schema {@code Plan}). The setup fields (classification to suggestionSource) are
 * filled only in the setup scope, the related data (carrier to nameHistory) only when included.
 */
public record PlanView(String code, String openEnrollmentQuarter, String name, String benefitTypeCode, Long offeringCarrierId,
                       String situs, String planCategoryCode, Boolean widelyAvailable, Boolean bundleExclusive,
                       String associatedPlanCode, LocalDate effectiveDate, LocalDate endDate, Long setupRequestId, PlanStatus status,
                       Classification classification, String newName, String bplCarrier, String previousBplCarrier,
                       SuggestionSource suggestionSource, CarrierRef carrier, List<PlanRegion> regions, BaseMapping baseMapping, List<NameRow> nameHistory) {

    public static PlanView of(PlanRow p, PlanStatus status) {
        return new PlanView(p.code(), p.quarter(), p.name(), p.benefitTypeCode(), p.offeringCarrierId(), p.situs(),
                p.planCategoryCode(), p.widelyAvailable(), p.bundleExclusive(), p.associatedPlanCode(), p.effectiveDate(),
                p.endDate(), p.setupRequestId(), status, null, null, null, null, null, null, null, null, null);
    }

    public PlanView inSetup(Classification classification, String newName, String bplCarrier, SuggestionSource suggestionSource) {
        return new PlanView(code, openEnrollmentQuarter, name, benefitTypeCode, offeringCarrierId, situs, planCategoryCode,
                widelyAvailable, bundleExclusive, associatedPlanCode, effectiveDate, endDate, setupRequestId, status,
                classification, newName, bplCarrier, previousBplCarrier, suggestionSource, carrier, regions, baseMapping, nameHistory);
    }

    /** DD-5 a: the BPL carrier of the plan's offering carrier when the plan's BPL carrier changed. */
    public PlanView withPreviousBplCarrier(String previousBplCarrier) {
        return new PlanView(code, openEnrollmentQuarter, name, benefitTypeCode, offeringCarrierId, situs, planCategoryCode,
                widelyAvailable, bundleExclusive, associatedPlanCode, effectiveDate, endDate, setupRequestId, status,
                classification, newName, bplCarrier, previousBplCarrier, suggestionSource, carrier, regions, baseMapping, nameHistory);
    }

    public PlanView with(CarrierRef carrier, List<PlanRegion> regions, BaseMapping baseMapping, List<NameRow> nameHistory) {
        return new PlanView(code, openEnrollmentQuarter, name, benefitTypeCode, offeringCarrierId, situs, planCategoryCode,
                widelyAvailable, bundleExclusive, associatedPlanCode, effectiveDate, endDate, setupRequestId, status,
                classification, newName, bplCarrier, previousBplCarrier, suggestionSource, carrier, regions, baseMapping, nameHistory);
    }
}
