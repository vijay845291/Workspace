package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

/** The whole set of NAICS codes that default to the bundle in a quarter, for the new plan year. */
public record NaicsCodesRequest(@NotNull(message = "codes is required") Set<@Size(max = 80) String> codes) {}
