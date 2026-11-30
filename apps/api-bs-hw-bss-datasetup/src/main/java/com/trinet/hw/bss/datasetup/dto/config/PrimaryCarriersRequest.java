package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.NotNull;
import java.util.Set;

/** The whole set of primary carrier rules of a carrier rule for the new plan year; an empty set removes them all. */
public record PrimaryCarriersRequest(@NotNull(message = "carrierRuleIds is required") Set<Long> carrierRuleIds) {}
