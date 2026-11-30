package com.trinet.hw.bss.datasetup.model;

/** One rule's outcome within a validation run. */
public record Evaluated(Rule rule, CheckResult check, String message, long durationMs) {}
