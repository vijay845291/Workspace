package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.Offerings;
import com.trinet.hw.bss.datasetup.model.CohortPlanYear;

/** PRD FR-46 — what is live, per plan year, exchange and OE quarter; nothing of a setup in progress (BR-06). */
public interface LiveOfferingService {

    /** One tile per exchange and quarter, in PRD Appendix A order, for {@code planYear} (null: the default year). */
    Offerings offerings(Integer planYear);

    /** The quarter's cohort plan year when the quarter is LIVE in {@code planYear}; 404 otherwise, 400 for an unknown exchange or quarter. */
    CohortPlanYear requireLive(String exchange, String quarter, int planYear);
}
