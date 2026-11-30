package com.trinet.hw.bss.datasetup.service.support;

import com.trinet.hw.bss.datasetup.dao.CarrierDao;
import com.trinet.hw.bss.datasetup.dao.PlanDao;
import com.trinet.hw.bss.datasetup.entity.SetupRequest;
import com.trinet.hw.bss.datasetup.model.LoadSummary;
import com.trinet.hw.bss.datasetup.model.LoadSummary.SuggestionSource;
import com.trinet.hw.bss.datasetup.util.Exchanges;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** TDD 8.1.4 — offering carrier suggestion for a NEW plan; first match wins. */
@Component
@RequiredArgsConstructor
public class CarrierSuggester {

    public record Suggestion(Long carrierId, SuggestionSource source) {}

    private final PlanDao plans;
    private final CarrierDao carriers;

    /** The same plan (benefit type + name) in another quarter of the exchange, else the BPL carrier's mapping, else by situs state. */
    public Suggestion suggest(String benefitTypeCode, String planName, String bplCarrier, String situs, String quarter, LocalDate start) {
        var other = plans.carrierOfSamePlanInOtherQuarter(benefitTypeCode, planName, Exchanges.otherQuartersOf(quarter));
        if (other.isPresent()) return new Suggestion(other.get(), SuggestionSource.OTHER_QUARTER);
        var mapped = carriers.idsOf(bplCarrier);
        if (mapped.size() == 1) return new Suggestion(mapped.get(0), SuggestionSource.SINGLE_MAPPING);
        if (mapped.size() > 1) {
            var inState = carriers.availableInState(mapped, situs, start);
            if (inState.size() == 1) return new Suggestion(inState.get(0), SuggestionSource.AVAILABILITY_STATE);
        }
        return new Suggestion(null, SuggestionSource.UNRESOLVED);
    }

    /**
     * Re-runs the suggestion for the setup's unresolved NEW plans after benefit type or carrier data changed
     * (offering carrier created or remapped, availability added). Returns the updated summary; the caller sets it back.
     */
    public LoadSummary resuggestUnresolved(SetupRequest r) {
        var summary = r.getLoadSummary().copy();
        var quarter = r.getOpenEnrollmentQuarter();
        var start = r.getPlanYearStartDate();
        var codes = summary.unresolvedPlans();
        for (var row : plans.plans(quarter, codes)) {
            var s = suggest(row.benefitTypeCode(), row.name(), summary.bplCarrierOf().get(row.code()), row.situs(), quarter, start);
            if (s.carrierId() == null) continue;
            plans.setCarrier(row.code(), quarter, start, s.carrierId());
            summary.carrierSuggestion().put(row.code(), s.source());
        }
        summary.unresolvedPlans().removeIf(c -> summary.carrierSuggestion().get(c) != SuggestionSource.UNRESOLVED);
        var nowMapped = carriers.idsByBplCarrier(summary.unmappedBplCarriers()).keySet();
        summary.unmappedBplCarriers().removeIf(nowMapped::contains);
        return summary;
    }
}
