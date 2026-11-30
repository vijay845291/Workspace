package com.trinet.hw.bss.datasetup.dto.config;

import com.trinet.hw.bss.datasetup.dto.common.RuleSetRef;
import com.trinet.hw.bss.datasetup.model.RowStatus;
import java.time.LocalDate;

/** An excess option of a rule set (FR-19). */
public record ExcessOptionView(Long id, RuleSetRef ruleSet, String code, String description, LocalDate effectiveFrom,
                               LocalDate effectiveTo, RowStatus status) {}
