package com.trinet.hw.bss.datasetup.dto.config;

import com.trinet.hw.bss.datasetup.model.RowStatus;
import java.time.LocalDate;
import java.util.List;

/** A cohort: the open-enrollment quarter and its plan years (FR-16). */
public record CohortView(Long id, String quarter, List<PlanYear> planYears) {

    /** One plan year of the cohort; {@code status} is where it stands today. */
    public record PlanYear(Long id, LocalDate startDate, LocalDate endDate, RowStatus status) {}
}
