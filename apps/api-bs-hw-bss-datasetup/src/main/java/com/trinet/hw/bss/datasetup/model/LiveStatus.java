package com.trinet.hw.bss.datasetup.model;

/** What the home page shows for one exchange, quarter and plan year (PRD FR-46, BR-06). */
public enum LiveStatus {
    LIVE, IN_SETUP, NOT_SET_UP;

    /**
     * A setup that is neither cancelled nor activated hides the quarter (IN_SETUP). Otherwise a cohort plan year makes it
     * LIVE, whether a setup activated it or it predates the workflow (migrated or legacy data).
     */
    public static LiveStatus of(boolean cohortPlanYearDefined, boolean setupInProgress) {
        if (setupInProgress) return IN_SETUP;
        return cohortPlanYearDefined ? LIVE : NOT_SET_UP;
    }
}
