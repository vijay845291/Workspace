package com.trinet.hw.bss.datasetup.dto.config;

import jakarta.validation.constraints.Size;

/** A disability option; only the fields sent change. */
public record DisabilityOptionRequest(@Size(max = 255) String description, @Size(max = 10) String region, Boolean isStandalone,
                                      @Size(max = 10) String offeredGroupTypeCode, Long displaySequence) {}
