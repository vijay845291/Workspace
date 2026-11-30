package com.trinet.hw.bss.datasetup.model;

import java.time.LocalDate;

/** Where a dated configuration row stands today: in effect, starting later, or already ended. */
public enum RowStatus {
    ACTIVE, FUTURE, EXPIRED;

    public static RowStatus of(LocalDate start, LocalDate end, LocalDate today) {
        if (start.isAfter(today)) return FUTURE;
        if (end.isBefore(today)) return EXPIRED;
        return ACTIVE;
    }
}
