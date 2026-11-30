package com.trinet.hw.bss.datasetup.dto;

import jakarta.validation.constraints.Size;

/** Target benefit type of a BPL type; null removes the mapping. */
public record MappingRequest(@Size(max = 10) String mappedBenefitTypeCode) {}
