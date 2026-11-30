package com.trinet.hw.bss.datasetup.model;

import java.time.LocalDate;

/** One plan year of a quarter's cohort; the plan year is the year it starts in. */
public record CohortPlanYear(Long id, Long cohortId, String quarter, LocalDate startDate, LocalDate endDate) {

    public int planYear() {
        return startDate.getYear();
    }

    public boolean contains(LocalDate day) {
        return !day.isBefore(startDate) && !day.isAfter(endDate);
    }
}
