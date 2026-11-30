package com.trinet.hw.bss.datasetup.dto.config;

import com.trinet.hw.bss.datasetup.dto.common.BenefitTypeRef;
import com.trinet.hw.bss.datasetup.dto.common.CohortRef;
import com.trinet.hw.bss.datasetup.dto.common.DisabilityOptionRef;
import com.trinet.hw.bss.datasetup.dto.common.PlanRef;
import com.trinet.hw.bss.datasetup.dto.common.RuleSetRef;
import com.trinet.hw.bss.datasetup.model.RowStatus;
import java.time.LocalDate;
import java.util.List;

/**
 * A bundle (FR-18) with the quarters it is offered in (each with its rule set and NAICS default codes), its disability
 * options and its default life and disability plans. Its plans are a separate paged list; {@code planCount} says how
 * many there are.
 */
public record BundleView(Long id, String name, String type, LocalDate effectiveFrom, LocalDate effectiveTo, RowStatus status,
                         long planCount, List<Quarter> quarters, List<DisabilityOptionRef> disabilityOptions,
                         List<DefaultPlan> defaultPlans) {

    public record Quarter(Long id, CohortRef cohort, RuleSetRef ruleSet, List<String> naicsCodes, LocalDate effectiveFrom,
                          LocalDate effectiveTo, RowStatus status) {}

    public record DefaultPlan(BenefitTypeRef benefitType, PlanRef plan) {}
}
