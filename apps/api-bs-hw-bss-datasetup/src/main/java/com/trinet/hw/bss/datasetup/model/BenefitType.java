package com.trinet.hw.bss.datasetup.model;

/** One benefit_type row: a BSS plan type, optionally mapped to another BSS type (BR-08). */
public record BenefitType(String code, String name, Integer displaySequence, String mappedCode) {}
