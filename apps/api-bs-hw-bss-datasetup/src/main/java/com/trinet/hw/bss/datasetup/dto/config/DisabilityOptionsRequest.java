package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.NotNull;
import java.util.Set;

/** The whole set of disability options a bundle offers in the new plan year. */
public record DisabilityOptionsRequest(@NotNull(message = "disabilityOptionIds is required") Set<Long> disabilityOptionIds) {}
