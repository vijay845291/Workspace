package com.trinet.hw.bss.datasetup.dto.config;

import com.trinet.hw.bss.datasetup.dto.common.BenefitTypeRef;
import com.trinet.hw.bss.datasetup.dto.common.PlanRef;
import com.trinet.hw.bss.datasetup.model.RowStatus;
import java.time.LocalDate;
import java.util.List;

/** A disability option (FR-19): the plans it is made of, and where and how it is offered. */
public record DisabilityOptionView(Long id, String description, String region, Boolean standalone, String offeredGroupTypeCode,
                                   Long displaySequence, LocalDate effectiveFrom, LocalDate effectiveTo, RowStatus status,
                                   List<OptionPlan> plans) {

    public record OptionPlan(Long id, BenefitTypeRef benefitType, PlanRef plan, String description, String shortDescription,
                       Boolean employeePaid, Boolean primaryPlan, Boolean taxFree) {}
}
