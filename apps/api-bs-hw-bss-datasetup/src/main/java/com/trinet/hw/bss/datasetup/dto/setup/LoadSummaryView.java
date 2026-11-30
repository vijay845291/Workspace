package com.trinet.hw.bss.datasetup.dto.setup;

import com.trinet.hw.bss.datasetup.model.LoadSummary.Classification;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * What the BPL load produced for a setup (FR-05): plans per classification, benefit types and BPL carriers BSS did not
 * know, how many new plans still have no offering carrier, and the issues to resolve.
 */
public record LoadSummaryView(LocalDateTime pulledAt, Map<Classification, Long> counts, List<String> newBenefitTypes,
                              List<String> unmappedBplCarriers, int plansWithoutCarrier, List<Issue> issues) {

    /** {@code id} is what the RESOLVE_ISSUE event sends back. */
    public record Issue(String id, String code, String planCode, String message) {}
}
