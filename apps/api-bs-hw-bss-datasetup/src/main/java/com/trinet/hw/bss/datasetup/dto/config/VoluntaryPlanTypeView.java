package com.trinet.hw.bss.datasetup.dto.config;

import com.trinet.hw.bss.datasetup.dto.common.BenefitTypeRef;
import com.trinet.hw.bss.datasetup.dto.common.RuleSetRef;
import com.trinet.hw.bss.datasetup.model.RowStatus;
import java.time.LocalDate;

/** A voluntary plan type of a rule set, in display order (FR-19). */
public record VoluntaryPlanTypeView(Long id, RuleSetRef ruleSet, BenefitTypeRef benefitType, String description,
                                    Integer displayOrder, LocalDate effectiveFrom, LocalDate effectiveTo, RowStatus status) {}
