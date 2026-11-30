package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.RuleChange;
import com.trinet.hw.bss.datasetup.dto.RuleInput;
import com.trinet.hw.bss.datasetup.dto.RuleTestRun;
import com.trinet.hw.bss.datasetup.dto.RuleView;
import com.trinet.hw.bss.datasetup.model.CheckResult;
import com.trinet.hw.bss.datasetup.model.Rule;
import java.util.List;

/**
 * FR-42 — the rule library. Every change is a new DRAFT version; a second Admin approves it before it runs.
 * A rule can be test-run against any setup before it is saved or approved; retiring takes every version out of use.
 */
public interface RuleService {

    /** The newest version of each rule, with the version that is live today (null when none is approved). */
    List<RuleView> list();

    /** One rule as {@link #list} shows it, with every version, newest first. */
    RuleView get(String ruleId);

    /** A new SQL rule, saved as DRAFT version 1. */
    Rule create(RuleInput in);

    /**
     * Definition fields: a new DRAFT version from the newest version with those fields changed (built-in rules keep their
     * code). {@code status} APPROVED: the newest DRAFT goes live (needs rule:approve; the approver must not be its author).
     * {@code status} RETIRED: the rule is no longer used. Both kinds together, or neither, is a 400.
     */
    Rule change(String ruleId, RuleChange change);

    /** Adds the rules the library does not have yet, as given (start-up seeding from rules.yml); returns how many were added. */
    int seedMissing(List<Rule> definitions);

    /** Runs a saved rule's newest version or an unsaved draft against a setup; nothing is stored. */
    CheckResult test(RuleTestRun run);
}
