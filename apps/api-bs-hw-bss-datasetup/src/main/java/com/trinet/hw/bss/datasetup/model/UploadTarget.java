package com.trinet.hw.bss.datasetup.model;

import com.trinet.hw.bss.datasetup.exception.ApiException;
import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Where a CSV upload goes (PRD FR-35): the API key and the table its rows land in. */
@Getter
@RequiredArgsConstructor
public enum UploadTarget {
    BUNDLE_PLANS("bundle-plans", "bundle_plan"),
    CARRIER_AVAILABILITY("carrier-availability", "offering_carrier_availability"),
    BASE_MAPPINGS("base-mappings", "offering_base_benefit_plan_mapping");

    private final String key;
    private final String table;

    public static UploadTarget of(String key) {
        return Arrays.stream(values()).filter(t -> t.key.equals(key)).findFirst()
                .orElseThrow(() -> ApiException.field("target", "Unknown upload target " + key + "; allowed: "
                        + String.join(", ", Arrays.stream(values()).map(UploadTarget::getKey).toList())));
    }

    public static Optional<UploadTarget> forTable(String table) {
        return Arrays.stream(values()).filter(t -> t.table.equals(table)).findFirst();
    }
}
