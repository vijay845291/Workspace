package com.trinet.hw.bss.datasetup.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/** Corrections to one new plan of a setup (FR-10, FR-11, FR-13); only the fields sent change. An empty associatedPlanCode clears it. */
public record PlanChange(Long offeringCarrierId,
                         @Size(max = 255) @Pattern(regexp = "(?s).*\\S.*", message = "Name must not be blank") String name,
                         @Size(max = 10) String planCategoryCode,
                         Boolean widelyAvailable,
                         Boolean bundleExclusive,
                         @Size(max = 24) String associatedPlanCode,
                         List<@Valid PlanRegion> regions,
                         @Valid BaseMappingChange baseMapping) {

    public boolean changesSomething() {
        return Stream.of(offeringCarrierId, name, planCategoryCode, widelyAvailable, bundleExclusive, associatedPlanCode, regions, baseMapping)
                .anyMatch(Objects::nonNull);
    }
}
