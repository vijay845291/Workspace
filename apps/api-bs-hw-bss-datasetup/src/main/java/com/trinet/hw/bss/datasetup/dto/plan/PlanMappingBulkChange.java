package com.trinet.hw.bss.datasetup.dto.plan;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

/**
 * The same change for several plans of a setup, all or none. For new plans: {@code offeringCarrierId}, a base plan (code and
 * description) or both. For continuing and going-away plans: one {@code goingAway} action with one reason.
 */
public record PlanMappingBulkChange(@NotEmpty(message = "Choose at least one plan") Set<String> planCodes,
                                    @NotNull(message = "Send the change") @Valid PlanMappingChange changes) {}
