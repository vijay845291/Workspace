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
  reports: {
    preview: `${BASE}/reports/preview`,
    validation: `${BASE}/reports/validation`,
    reconciliation: `${BASE}/reports/reconciliation`,
    cancellation: `${BASE}/reports/cancellation`,
  },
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
    summary: `${BASE}/plan-mapping/summary`,
    newPlans: `${BASE}/plan-mapping/new`,
    newPlan: (code: string) => `${BASE}/plan-mapping/new/${enc(code)}`,
    basePlansImport: `${BASE}/plan-mapping/new/base-plans/import`,
    continuing: `${BASE}/plan-mapping/continue`,
    continuingPlan: (code: string) => `${BASE}/plan-mapping/continue/${enc(code)}`,
    goingAway: `${BASE}/plan-mapping/going-away`,
    goingAwayPlan: (code: string) => `${BASE}/plan-mapping/going-away/${enc(code)}`,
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
    flags: (ruleSetId: number) => `${BASE}/rules/rule-sets/${ruleSetId}/flags`,
    flag: (ruleSetId: number, flagId: number) => `${BASE}/rules/rule-sets/${ruleSetId}/flags/${flagId}`,
    configs: (ruleSetId: number) => `${BASE}/rules/rule-sets/${ruleSetId}/configs`,
    config: (ruleSetId: number, configId: number) => `${BASE}/rules/rule-sets/${ruleSetId}/configs/${configId}`,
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
    excessOptions: `${BASE}/supplements/excess-options`,
    excessOption: (optionId: number) => `${BASE}/supplements/excess-options/${optionId}`,
    voluntaryPlanTypes: `${BASE}/supplements/voluntary-plan-types`,
    voluntaryPlanType: (typeId: number) => `${BASE}/supplements/voluntary-plan-types/${typeId}`,
  },
  offering: { root: `${BASE}/offering` },
  livePlans: {
    root: `${BASE}/live-plans`,
    byCode: (code: string) => `${BASE}/live-plans/${enc(code)}`,
  },
  activePlans: { root: `${BASE}/active-plans` },
  validationRules: {
    root: `${BASE}/validation-rules`,
    byId: (ruleId: string) => `${BASE}/validation-rules/${ruleId}`,
    testRuns: `${BASE}/validation-rules/test-runs`,
  },
  audit: { root: `${BASE}/audit` },
} as const;
