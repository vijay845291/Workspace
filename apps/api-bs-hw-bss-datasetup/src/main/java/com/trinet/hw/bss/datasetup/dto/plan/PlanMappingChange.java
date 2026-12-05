package com.trinet.hw.bss.datasetup.dto.plan;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.trinet.hw.bss.datasetup.dto.BaseMappingChange;
import com.trinet.hw.bss.datasetup.dto.PlanChange;
import com.trinet.hw.bss.datasetup.dto.PlanRegion;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * A change to one plan of a setup in Phase 03; only the fields sent change, and they must fit the plan's classification.
 * NEW: carrier, name, category, flags, associated plan, regions and base plan (FR-10, FR-11, FR-13). CONTINUING or RENAMED:
 * {@code newName} (an empty name removes the rename) and {@code goingAway} END. GOING_AWAY: {@code goingAway} CONFIRM, KEEP,
 * RESET or REMOVE (FR-12, BR-07).
 */
public record PlanMappingChange(Long offeringCarrierId,
                                @Size(max = 255) @Pattern(regexp = "(?s).*\\S.*", message = "Name must not be blank") String name,
                                @Size(max = 10) String planCategoryCode,
                                Boolean widelyAvailable,
                                Boolean bundleExclusive,
                                @Size(max = 24) String associatedPlanCode,
                                List<@Valid PlanRegion> regions,
                                @Valid BaseMappingChange baseMapping,
                                @Size(max = 255) String newName,
                                @Valid GoingAwayChange goingAway) {

    /** END ends a continuing plan by hand; CONFIRM, KEEP and RESET decide a going-away plan; REMOVE takes a hand-ended plan off the list. */
    public enum Action { END, CONFIRM, KEEP, RESET, REMOVE }

    /** A reason is required for END and KEEP. */
    public record GoingAwayChange(@NotNull(message = "Action is required") Action action, @Size(max = 1000) String reason) {}

    @JsonIgnore
    public boolean hasNewPlanFields() {
        return Stream.of(offeringCarrierId, name, planCategoryCode, widelyAvailable, bundleExclusive, associatedPlanCode, regions, baseMapping)
                .anyMatch(Objects::nonNull);
    }

    @JsonIgnore
    public boolean isEmpty() {
        return !hasNewPlanFields() && newName == null && goingAway == null;
    }

    @JsonIgnore
    public PlanChange newPlanChange() {
        return new PlanChange(offeringCarrierId, name, planCategoryCode, widelyAvailable, bundleExclusive, associatedPlanCode, regions, baseMapping);
    }
}
