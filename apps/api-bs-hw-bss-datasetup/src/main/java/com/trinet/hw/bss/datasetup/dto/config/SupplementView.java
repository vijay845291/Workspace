package com.trinet.hw.bss.datasetup.dto.config;

import com.trinet.hw.bss.datasetup.dto.common.BenefitTypeRef;
import com.trinet.hw.bss.datasetup.dto.common.RuleSetRef;
import com.trinet.hw.bss.datasetup.model.RowStatus;
import java.time.LocalDate;

/**
 * A supplement of a rule set (FR-19). EXCESS: an excess option with its {@code code}. VOLUNTARY: a voluntary plan type with
 * its {@code benefitType} and {@code displayOrder}. The fields of the other type are absent.
 */
public record SupplementView(Long id, SupplementType type, RuleSetRef ruleSet, String code, BenefitTypeRef benefitType,
                             String description, Integer displayOrder, LocalDate effectiveFrom, LocalDate effectiveTo,
                             RowStatus status) {

    /** EXCESS: extra life, AD&D or disability coverage; VOLUNTARY: a voluntary plan type offered to employees. */
    public enum SupplementType { EXCESS, VOLUNTARY }
}
