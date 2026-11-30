package com.trinet.hw.bss.datasetup.dto;

public record BenefitTypeView(String code, String name, Integer displaySequence, String mappedBenefitTypeCode,
                              boolean newInSetup, long setupPlans) {}
