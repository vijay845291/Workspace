import { RunSummary, Stage } from '../../core/models';

export const STAGES: { code: Stage; label: string }[] = [
  { code: 'LOAD', label: 'BPL intake' },
  { code: 'P02', label: 'Benefit types and carriers' },
  { code: 'P03', label: 'Plan mapping' },
  { code: 'P04', label: 'Plan-year setup' },
  { code: 'P05', label: 'Full validation' },
  { code: 'P06', label: 'Reconciliation' },
  { code: 'NIGHTLY', label: 'Nightly' },
];

export const AREAS = ['BPL', 'FOUNDATION', 'PLANS', 'RULES', 'BUNDLES', 'DISABILITY', 'DATES', 'COMPARE', 'RECONCILE'];

/** Reader names of the rule areas; the codes stay as stored (FOUNDATION is Phase 02, benefit types and carriers). */
const AREA_LABELS: Record<string, string> = {
  BPL: 'BPL intake', FOUNDATION: 'Benefit types and carriers', PLANS: 'Plans', RULES: 'Rules', BUNDLES: 'Bundles',
  DISABILITY: 'Disability', DATES: 'Dates', COMPARE: 'Compare', RECONCILE: 'Reconcile',
};

export const areaLabel = (area: string | null | undefined) =>
  area ? AREA_LABELS[area] ?? area.charAt(0) + area.slice(1).toLowerCase() : '';

export const stageLabel = (stage: string) => STAGES.find((s) => s.code === stage)?.label ?? stage;

export const TRIGGER: Record<RunSummary['trigger'], string> = {
  LOAD: 'After BPL load', PHASE: 'Phase completion', MANUAL: 'Run by a user', FULL: 'Full validation', ACTIVATION: 'After activation', NIGHTLY: 'Nightly',
};

export const OUTCOME_TONE: Record<RunSummary['outcome'], string> = { PASS: 'green', WARN: 'amber', FAIL: 'red' };
