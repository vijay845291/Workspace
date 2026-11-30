package com.trinet.hw.bss.datasetup.dto.common;

/** A rule set as other rows refer to it; rule sets have no name, so the cohort quarter identifies it to a reader. */
public record RuleSetRef(Long id, String quarter) {}
