package com.trinet.hw.bss.datasetup.dto.config;

/** Offers a bundle in a cohort under one of its rule sets; on change only {@code offeringRuleSetId} changes. */
public record BundleQuarterRequest(Long cohortId, Long offeringRuleSetId) {}
