package com.trinet.hw.bss.datasetup.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Result of the Phase 01 load (FR-05), kept on the setup. Treat as immutable on the entity:
 * change a {@link #copy()} and set it back so JPA sees the change.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record LoadSummary(
        Map<String, Classification> classification,
        Map<String, SuggestionSource> carrierSuggestion,
        Map<String, String> bplCarrierOf,
        Map<String, String> renamedTo,
        List<String> newBenefitTypes,
        List<String> unmappedBplCarriers,
        List<String> unresolvedPlans,
        List<Issue> issues) {

    public enum Classification { NEW, CONTINUING, CONTINUING_RENAMED, GOING_AWAY }

    /** TDD 8.1.4 — first match wins; MANUAL once a user assigns the carrier. */
    public enum SuggestionSource { OTHER_QUARTER, SINGLE_MAPPING, AVAILABILITY_STATE, UNRESOLVED, MANUAL }

    /** {@code id} (code:planCode) is what RESOLVE_ISSUE sends back; it is derived, so a stored id is ignored on read. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Issue(String code, String planCode, String message) {
        public static final String ID_SEPARATOR = ":";

        public String getId() {
            return code + ID_SEPARATOR + planCode;
        }
    }

    public static LoadSummary empty() {
        return new LoadSummary(new LinkedHashMap<>(), new LinkedHashMap<>(), new LinkedHashMap<>(), new LinkedHashMap<>(),
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
    }

    public LoadSummary copy() {
        return new LoadSummary(new LinkedHashMap<>(classification), new LinkedHashMap<>(carrierSuggestion),
                new LinkedHashMap<>(bplCarrierOf), new LinkedHashMap<>(renamedTo), new ArrayList<>(newBenefitTypes),
                new ArrayList<>(unmappedBplCarriers), new ArrayList<>(unresolvedPlans), new ArrayList<>(issues));
    }

    public List<String> codesOf(Classification c) {
        return classification.entrySet().stream().filter(e -> e.getValue() == c).map(Map.Entry::getKey).toList();
    }

    public boolean hasIssue(String code, String planCode) {
        return issues.stream().anyMatch(i -> i.code().equals(code) && i.planCode().equals(planCode));
    }

    public Map<Classification, Long> getCounts() {
        var counts = new EnumMap<Classification, Long>(Classification.class);
        for (var c : Classification.values()) counts.put(c, 0L);
        classification.values().forEach(c -> counts.merge(c, 1L, Long::sum));
        return counts;
    }
}
