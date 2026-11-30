package com.trinet.hw.bss.datasetup.dto.config;

import com.trinet.hw.bss.datasetup.dto.CarrierRef;
import com.trinet.hw.bss.datasetup.dto.common.BasePlanRef;
import com.trinet.hw.bss.datasetup.dto.common.BenefitTypeRef;
import com.trinet.hw.bss.datasetup.model.RowStatus;
import java.time.LocalDate;

/** A base plan offered in a bundle by one carrier for one benefit type (FR-18). */
public record BundlePlanView(Long id, BasePlanRef basePlan, CarrierRef carrier, BenefitTypeRef benefitType,
                             LocalDate effectiveFrom, LocalDate effectiveTo, RowStatus status) {}
