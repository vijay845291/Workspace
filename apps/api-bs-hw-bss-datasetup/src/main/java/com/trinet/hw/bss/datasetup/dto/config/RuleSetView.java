package com.trinet.hw.bss.datasetup.dto.config;

import com.trinet.hw.bss.datasetup.dto.common.CohortRef;
import com.trinet.hw.bss.datasetup.model.RowStatus;
import java.time.LocalDate;
import java.util.List;

/**
 * A rule set of a cohort with its flags (on or off) and configs (values) (FR-17). {@code effectiveTo} null means
 * open-ended; {@code status} is where the row stands today.
 */
public record RuleSetView(Long id, CohortRef cohort, LocalDate effectiveFrom, LocalDate effectiveTo, RowStatus status,
                          List<Flag> flags, List<Config> configs) {

    public record Flag(Long id, String key, Boolean value, String description, LocalDate effectiveFrom, LocalDate effectiveTo,
                       RowStatus status) {}

    public record Config(Long id, String key, String value, String description, LocalDate effectiveFrom, LocalDate effectiveTo,
                         RowStatus status) {}
}
