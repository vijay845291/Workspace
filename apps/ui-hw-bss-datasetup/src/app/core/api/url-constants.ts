/**
 * Every API path, by category, as the backend's URLConstants defines them. All paths live under /v1/setup; the
 * category API services build their URLs only from here.
 */
const BASE = '/api-bs-hw-bss-datasetup/v1/setup';
const enc = (value: string) => encodeURIComponent(value);

export const URLS = {
  setup: {
    root: BASE,
    byId: (setupId: number) => `${BASE}/${setupId}`,
    transitions: (setupId: number) => `${BASE}/${setupId}/transitions`,
    loadSummary: (setupId: number) => `${BASE}/${setupId}/load-summary`,
    phaseHistory: (setupId: number) => `${BASE}/${setupId}/phase-history`,
  },
  windows: {
    root: `${BASE}/windows`,
    byId: (windowId: number) => `${BASE}/windows/${windowId}`,
  },
  validation: {
    checks: `${BASE}/validation/checks`,
    runs: `${BASE}/validation/runs`,
    run: (runId: number) => `${BASE}/validation/runs/${runId}`,
  },
  /** One report path by type: preview, validation, reconciliation or cancellation. */
  reports: (type: 'preview' | 'validation' | 'reconciliation' | 'cancellation') => `${BASE}/reports/${type}`,
  benefitTypes: {
    root: `${BASE}/benefit-types`,
    mapping: (code: string) => `${BASE}/benefit-types/${enc(code)}/mapping`,
  },
  carrier: {
    root: `${BASE}/carrier`,
    byId: (carrierId: number) => `${BASE}/carrier/${carrierId}`,
    availability: (carrierId: number) => `${BASE}/carrier/${carrierId}/availability`,
    availabilityRow: (carrierId: number, rowId: number) => `${BASE}/carrier/${carrierId}/availability/${rowId}`,
    availabilityImport: `${BASE}/carrier/availability/import`,
  },
  carrierMapping: {
    root: `${BASE}/carrier-mapping`,
  },
  planMapping: {
    root: `${BASE}/plan-mapping`,
    plan: (code: string) => `${BASE}/plan-mapping/${enc(code)}`,
    basePlansImport: `${BASE}/plan-mapping/base-plans/import`,
  },
  cohort: {
    root: `${BASE}/cohort`,
    byId: (cohortId: number) => `${BASE}/cohort/${cohortId}`,
    planYears: (cohortId: number) => `${BASE}/cohort/${cohortId}/plan-years`,
    planYear: (cohortId: number, planYearId: number) => `${BASE}/cohort/${cohortId}/plan-years/${planYearId}`,
  },
  rules: {
    ruleSets: `${BASE}/rules/rule-sets`,
    ruleSet: (ruleSetId: number) => `${BASE}/rules/rule-sets/${ruleSetId}`,
    /** Flags and configs of a rule set, told apart by kind. */
    entries: (ruleSetId: number) => `${BASE}/rules/rule-sets/${ruleSetId}/entries`,
    entry: (ruleSetId: number, entryId: number) => `${BASE}/rules/rule-sets/${ruleSetId}/entries/${entryId}`,
    carrierRules: `${BASE}/rules/carrier-rules`,
    carrierRule: (carrierRuleId: number) => `${BASE}/rules/carrier-rules/${carrierRuleId}`,
    primaryCarriers: (carrierRuleId: number) => `${BASE}/rules/carrier-rules/${carrierRuleId}/primary-carriers`,
  },
  bundle: {
    root: `${BASE}/bundle`,
    byId: (bundleId: number) => `${BASE}/bundle/${bundleId}`,
    plans: (bundleId: number) => `${BASE}/bundle/${bundleId}/plans`,
    plan: (bundleId: number, planId: number) => `${BASE}/bundle/${bundleId}/plans/${planId}`,
    plansImport: `${BASE}/bundle/plans/import`,
    quarters: (bundleId: number) => `${BASE}/bundle/${bundleId}/quarters`,
    quarter: (bundleId: number, quarterId: number) => `${BASE}/bundle/${bundleId}/quarters/${quarterId}`,
    naicsCodes: (bundleId: number, quarterId: number) => `${BASE}/bundle/${bundleId}/quarters/${quarterId}/naics-codes`,
    disabilityOptions: (bundleId: number) => `${BASE}/bundle/${bundleId}/disability-options`,
    defaultPlans: (bundleId: number) => `${BASE}/bundle/${bundleId}/default-plans`,
  },
  lifeDisability: {
    options: `${BASE}/life-disability/options`,
    option: (optionId: number) => `${BASE}/life-disability/options/${optionId}`,
    plans: (optionId: number) => `${BASE}/life-disability/options/${optionId}/plans`,
    plan: (optionId: number, planId: number) => `${BASE}/life-disability/options/${optionId}/plans/${planId}`,
  },
  supplements: {
    root: `${BASE}/supplements`,
    byId: (supplementId: number) => `${BASE}/supplements/${supplementId}`,
  },
  offering: { root: `${BASE}/offering` },
  /** Plans of a quarter: with exchange and planYear the live quarter; with asOf the active plans on that date. */
  plans: {
    root: `${BASE}/plans`,
    byCode: (code: string) => `${BASE}/plans/${enc(code)}`,
  },
  validationRules: {
    root: `${BASE}/validation-rules`,
    byId: (ruleId: string) => `${BASE}/validation-rules/${ruleId}`,
    testRuns: `${BASE}/validation-rules/test-runs`,
  },
  audit: { root: `${BASE}/audit` },
} as const;
