package com.trinet.hw.bss.datasetup.dto;

import com.trinet.hw.bss.datasetup.model.Rule;
import java.util.List;

/** A rule as the library shows it (API schema {@code ValidationRule}): its newest version, the live version, and every version when included. */
public record RuleView(Rule rule, Integer liveVersion, List<Rule> versions) {}
