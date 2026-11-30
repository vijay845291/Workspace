package com.trinet.hw.bss.datasetup.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * When rules run. A rule lists the stages it belongs to; a run of a stage selects every rule tagged with one of
 * {@link #tags()}: completing Phase 03 re-checks Phase 02 (DD-4), completing Phase 04 re-checks Phases 02 and 03 (FR-22),
 * and full validation (P05) runs them all. The checks report of a phase selects the same rules.
 */
public enum Stage {
    LOAD, P02, P03, P04, P05, P06, NIGHTLY;

    public Set<Stage> tags() {
        return switch (this) {
            case P03 -> EnumSet.of(P02, P03);
            case P04 -> EnumSet.of(P02, P03, P04);
            case P05 -> EnumSet.of(P02, P03, P04, P05);
            default -> EnumSet.of(this);
        };
    }

    public static Stage of(Phase phase) {
        return valueOf(phase.name());
    }
}
