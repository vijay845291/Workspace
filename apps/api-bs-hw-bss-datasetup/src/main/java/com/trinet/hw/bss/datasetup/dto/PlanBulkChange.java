package com.trinet.hw.bss.datasetup.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import java.util.Set;

/** The same offering carrier (FR-10), base plan (FR-13) or both for several new plans of a setup, all or none. */
public record PlanBulkChange(@NotEmpty(message = "Choose at least one plan") Set<String> planCodes,
                             Long offeringCarrierId,
                             @Valid BaseMappingBulkChange baseMapping) {

    @JsonIgnore
    @AssertTrue(message = "Send offeringCarrierId, baseMapping or both")
    public boolean isChangeGiven() {
        return offeringCarrierId != null || baseMapping != null;
    }
}
