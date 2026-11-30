package com.trinet.hw.bss.datasetup.util;

import java.time.LocalDate;

/**
 * The one place for effective-dating rules: a new record starts on the first day of the new plan year,
 * a stopping record ends on the day before it, and a record with no planned end is open-ended.
 */
public final class EffectiveDates {

    /** End date of a record with no planned end. */
    public static final LocalDate OPEN_END = LocalDate.of(9999, 12, 31);

    private EffectiveDates() {}

    /** End date for a record that stops when the plan year starting on {@code planYearStart} begins. */
    public static LocalDate endBefore(LocalDate planYearStart) {
        return planYearStart.minusDays(1);
    }

    /** The end date as the API shows it: {@code null} for an open-ended record, never the 9999-12-31 sentinel. */
    public static LocalDate endOrNull(LocalDate endDate) {
        return isOpenEnded(endDate) ? null : endDate;
    }

    public static boolean isOpenEnded(LocalDate endDate) {
        return OPEN_END.equals(endDate);
    }
}
