package com.trinet.hw.bss.datasetup.controller;

/**
 * Every API path, grouped by screen category. All paths live under {@code /v1/setup}; a category's controller maps its
 * {@code ROOT} and the relative paths below it. Setup-scoped reads and every write take the setup as the query
 * parameter {@code setupId}; read-only screens take {@code exchange}, {@code quarter} and {@code planYear}.
 */
public final class URLConstants {

    public static final String BASE = "/v1/setup";

    /** Path variables. {@code setupId} is numeric so it never matches a category name. */
    public static final String SETUP_ID = "/{setupId:\\d+}";

    private URLConstants() {}

    /** The setups themselves: list, create, one setup, its workflow, load summary and phase history. */
    public static final class Setup {
        public static final String ROOT = BASE;
        public static final String BY_ID = SETUP_ID;
        public static final String TRANSITIONS = SETUP_ID + "/transitions";
        public static final String LOAD_SUMMARY = SETUP_ID + "/load-summary";
        public static final String PHASE_HISTORY = SETUP_ID + "/phase-history";

        private Setup() {}
    }

    /** Renewal windows (FR-01). */
    public static final class Windows {
        public static final String ROOT = BASE + "/windows";
        public static final String BY_ID = "/{windowId}";

        private Windows() {}
    }

    /** Phase checks and stored validation runs (FR-21, FR-40, FR-41). */
    public static final class Validation {
        public static final String ROOT = BASE + "/validation";
        public static final String CHECKS = "/checks";
        public static final String RUNS = "/runs";
        public static final String RUN = "/runs/{runId}";

        private Validation() {}
    }

    /** Reports of a setup: preview before approval, stored validation, reconciliation, cancellation. */
    public static final class Reports {
        public static final String ROOT = BASE + "/reports";
        /** preview, validation, reconciliation or cancellation. */
        public static final String REPORT = "/{type}";

        private Reports() {}
    }

    /** Phase 02: benefit types and their mapping (FR-07, BR-08). */
    public static final class BenefitTypes {
        public static final String ROOT = BASE + "/benefit-types";
        public static final String MAPPING = "/{code}/mapping";

        private BenefitTypes() {}
    }

    /** Phase 02: offering carriers and their ZIP availability (FR-08). */
    public static final class Carrier {
        public static final String ROOT = BASE + "/carrier";
        public static final String BY_ID = "/{carrierId}";
        public static final String AVAILABILITY = "/{carrierId}/availability";
        public static final String AVAILABILITY_ROW = "/{carrierId}/availability/{rowId}";
        public static final String AVAILABILITY_IMPORT = "/availability/import";

        private Carrier() {}
    }

    /** Phase 02: which offering carriers serve each BPL carrier of the setup (FR-08). */
    public static final class CarrierMapping {
        public static final String ROOT = BASE + "/carrier-mapping";

        private CarrierMapping() {}
    }

    /** Phase 03: the plans of a setup in one list, filtered by classification (FR-10 to FR-13). */
    public static final class PlanMapping {
        public static final String ROOT = BASE + "/plan-mapping";
        public static final String PLAN = "/{planCode}";
        public static final String BASE_PLANS_IMPORT = "/base-plans/import";

        private PlanMapping() {}
    }

    /** Phase 04: cohorts and their plan years (FR-16). */
    public static final class Cohort {
        public static final String ROOT = BASE + "/cohort";
        public static final String BY_ID = "/{cohortId}";
        public static final String PLAN_YEARS = "/{cohortId}/plan-years";
        public static final String PLAN_YEAR = "/{cohortId}/plan-years/{planYearId}";

        private Cohort() {}
    }

    /** Phase 04: rule sets with their flags and configs, and carrier rules (FR-17). */
    public static final class Rules {
        public static final String ROOT = BASE + "/rules";
        public static final String RULE_SETS = "/rule-sets";
        public static final String RULE_SET = "/rule-sets/{ruleSetId}";
        /** Flags and configs of a rule set, told apart by {@code kind}. */
        public static final String ENTRIES = "/rule-sets/{ruleSetId}/entries";
        public static final String ENTRY = "/rule-sets/{ruleSetId}/entries/{entryId}";
        public static final String CARRIER_RULES = "/carrier-rules";
        public static final String CARRIER_RULE = "/carrier-rules/{carrierRuleId}";
        public static final String PRIMARY_CARRIERS = "/carrier-rules/{carrierRuleId}/primary-carriers";

        private Rules() {}
    }

    /** Phase 04: bundles, their plans, quarters, NAICS codes, disability options and default plans (FR-18). */
    public static final class Bundle {
        public static final String ROOT = BASE + "/bundle";
        public static final String BY_ID = "/{bundleId}";
        public static final String PLANS = "/{bundleId}/plans";
        public static final String PLAN = "/{bundleId}/plans/{planId}";
        public static final String PLANS_IMPORT = "/plans/import";
        public static final String QUARTERS = "/{bundleId}/quarters";
        public static final String QUARTER = "/{bundleId}/quarters/{quarterId}";
        public static final String NAICS_CODES = "/{bundleId}/quarters/{quarterId}/naics-codes";
        public static final String DISABILITY_OPTIONS = "/{bundleId}/disability-options";
        public static final String DEFAULT_PLANS = "/{bundleId}/default-plans";

        private Bundle() {}
    }

    /** Phase 04: disability options and the plans they are made of (FR-19). */
    public static final class LifeDisability {
        public static final String ROOT = BASE + "/life-disability";
        public static final String OPTIONS = "/options";
        public static final String OPTION = "/options/{optionId}";
        public static final String OPTION_PLANS = "/options/{optionId}/plans";
        public static final String OPTION_PLAN = "/options/{optionId}/plans/{planId}";

        private LifeDisability() {}
    }

    /** Phase 04: supplements of a rule set, by type: excess options and voluntary plan types (FR-19). */
    public static final class Supplements {
        public static final String ROOT = BASE + "/supplements";
        public static final String BY_ID = "/{supplementId}";

        private Supplements() {}
    }

    /** Home and Offering overview: one tile per exchange and quarter of a plan year (FR-46). */
    public static final class Offering {
        public static final String ROOT = BASE + "/offering";

        private Offering() {}
    }

    /**
     * Plans of a quarter for read-only screens and downstream services (FR-30, FR-46): with {@code exchange} and
     * {@code planYear} the live quarter on its plan-year start date; with {@code asOf} (default today) the active plans on that
     * date. Service accounts may use only the date form.
     */
    public static final class Plans {
        public static final String ROOT = BASE + "/plans";
        public static final String BY_CODE = "/{planCode}";

        private Plans() {}
    }

    /** The validation rule library (FR-42). */
    public static final class ValidationRules {
        public static final String ROOT = BASE + "/validation-rules";
        public static final String BY_ID = "/{ruleId}";
        public static final String TEST_RUNS = "/test-runs";

        private ValidationRules() {}
    }

    /** The audit log (FR-36, BR-12). */
    public static final class Audit {
        public static final String ROOT = BASE + "/audit";

        private Audit() {}
    }
}
