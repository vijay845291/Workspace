package com.trinet.hw.bss.datasetup.model;

import java.time.LocalDateTime;

/** One going-away plan of a setup (BR-07). CONFIRMED entries end on S − 1 at activation. */
public record GoingAwayEntry(String planCode, Source source, Decision decision, String reason,
                             String decidedBy, LocalDateTime decidedAt) {

    public enum Source { MISSING_FROM_BPL, MANUAL }

    public enum Decision { PENDING, CONFIRMED, KEPT }

    public static GoingAwayEntry proposed(String planCode) {
        return new GoingAwayEntry(planCode, Source.MISSING_FROM_BPL, Decision.PENDING, null, null, null);
    }
}
