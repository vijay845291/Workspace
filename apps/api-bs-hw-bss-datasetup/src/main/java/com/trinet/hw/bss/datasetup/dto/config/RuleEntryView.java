package com.trinet.hw.bss.datasetup.dto.config;

import com.trinet.hw.bss.datasetup.model.RowStatus;
import java.time.LocalDate;

/** A flag or config of a rule set (FR-17). A flag's value is "true" or "false"; a config's value is any text. */
public record RuleEntryView(Long id, Kind kind, String key, String value, String description, LocalDate effectiveFrom,
                            LocalDate effectiveTo, RowStatus status) {

    /** FLAG: a yes-or-no rule; CONFIG: a value. */
    public enum Kind { FLAG, CONFIG }
}
