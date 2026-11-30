import type { ConfigGroupKey } from './config-groups';
import { Classification, Phase, RequestStatus, RowStatus, SuggestionSource } from './models';

export const PHASES: { code: Phase; name: string }[] = [
  { code: 'P01', name: 'Pull & load' },
  { code: 'P02', name: 'Benefit types and carriers' },
  { code: 'P03', name: 'Plan mapping' },
  { code: 'P04', name: 'Plan-year setup' },
  { code: 'P05', name: 'Review & approve' },
  { code: 'P06', name: 'Activate' },
];

export const phaseName = (p: Phase | null | undefined) => PHASES.find((x) => x.code === p)?.name ?? '';

export const STATUS: Record<RequestStatus, { label: string; tone: string }> = {
  PENDING: { label: 'Pending', tone: 'blue' },
  IN_PROGRESS: { label: 'Loading', tone: 'blue' },
  MAPPING: { label: 'Mapping', tone: 'violet' },
  CONFIGURING: { label: 'Configuring', tone: 'violet' },
  AWAITING_APPROVAL: { label: 'Awaiting approval', tone: 'amber' },
  ACTIVATING: { label: 'Activating', tone: 'blue' },
  COMPLETED: { label: 'Completed', tone: 'green' },
  RETURNED: { label: 'Returned', tone: 'amber' },
  FAILED: { label: 'Failed', tone: 'red' },
  CANCELLED: { label: 'Cancelled', tone: 'grey' },
};

export const CLASS: Record<Classification, { label: string; tone: string }> = {
  NEW: { label: 'New', tone: 'blue' },
  CONTINUING: { label: 'Continuing', tone: 'grey' },
  CONTINUING_RENAMED: { label: 'Renamed', tone: 'violet' },
  GOING_AWAY: { label: 'Going away', tone: 'amber' },
};

export const SOURCE: Record<SuggestionSource, string> = {
  OTHER_QUARTER: 'Same plan in another quarter',
  SINGLE_MAPPING: 'Only mapped carrier',
  AVAILABILITY_STATE: 'Available in situs state',
  UNRESOLVED: 'No suggestion',
  MANUAL: 'Assigned by a user',
};

/**
 * Plan-year configuration groups (D-31): screen title, the validation rules of their area (rule ID prefixes), what one
 * parent row is called and which of its columns name it, and the title of each part.
 */
export interface ConfigGroupDef {
  key: ConfigGroupKey;
  title: string;
  rulePrefixes: string[];
  itemName: string;
  titleColumns: string[];
  partTitles: Record<string, string>;
}

export const CONFIG_GROUPS: ConfigGroupDef[] = [
  { key: 'cohorts', title: 'Cohorts', rulePrefixes: ['COH'], itemName: 'Cohort', titleColumns: ['openEnrollmentQuarter'],
    partTitles: { planYears: 'Plan years' } },
  { key: 'rule-sets', title: 'Rule sets', rulePrefixes: ['RUL'], itemName: 'Rule set', titleColumns: [],
    partTitles: { flags: 'Flags', configs: 'Configs' } },
  { key: 'carrier-rules', title: 'Carrier rules', rulePrefixes: [], itemName: 'Carrier rule', titleColumns: ['offeringCarrierId', 'benefitTypeCode'],
    partTitles: { primaries: 'Primary carriers' } },
  { key: 'bundles', title: 'Bundles', rulePrefixes: ['BUN', 'NAI'], itemName: 'Bundle', titleColumns: ['name'],
    partTitles: { plans: 'Plans', quarters: 'Quarters and rule set', naicsDefaults: 'NAICS defaults', disabilityOptions: 'Disability options',
      defaultPlans: 'Default life and disability plans' } },
  { key: 'disability-options', title: 'Disability options', rulePrefixes: ['DIS'], itemName: 'Disability option', titleColumns: ['description'],
    partTitles: { plans: 'Plans' } },
  { key: 'supplements', title: 'Supplements', rulePrefixes: ['SUP'], itemName: 'Rule set', titleColumns: [],
    partTitles: { excessOptions: 'Excess options', voluntaryPlanTypes: 'Voluntary plan types' } },
];

export const configGroup = (key: string | null | undefined) => CONFIG_GROUPS.find((g) => g.key === key) ?? null;

/** Where a dated configuration row stands today. */
export const ROW_STATUS: Record<RowStatus, { label: string; tone: string }> = {
  ACTIVE: { label: 'Active', tone: 'green' },
  FUTURE: { label: 'Future', tone: 'blue' },
  EXPIRED: { label: 'Expired', tone: 'grey' },
};

/** "offering_rule_set_id" → "Offering rule set"; "isPrimaryCarrier" → "Primary carrier". */
export const columnLabel = (json: string) => {
  const words = json.replace(/([A-Z])/g, ' $1').toLowerCase().split(' ').filter((w) => w && w !== 'id' && w !== 'is');
  const s = words.join(' ');
  return s ? s[0].toUpperCase() + s.slice(1) : json;
};

export function formatDate(value: string | null | undefined): string {
  if (!value) return '—';
  if (value.startsWith('9999')) return 'Open';
  const d = new Date(value.length === 10 ? value + 'T00:00:00' : value);
  if (isNaN(d.getTime())) return value;
  const date = d.toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });
  return value.length === 10 ? date : `${date}, ${d.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' })}`;
}

/** The day before an ISO date (for the plan-year start date: the day before the new plan year starts), computed on the calendar date with no time-zone shift. */
export function dayBefore(iso: string | null | undefined): string | null {
  if (!iso) return null;
  const [y, m, d] = iso.split('-').map(Number);
  const prev = new Date(Date.UTC(y, m - 1, d - 1));
  return prev.toISOString().slice(0, 10);
}

/** "1 plan", "1,163 plans". */
export const plural = (n: number, noun: string) => `${n.toLocaleString('en-US')} ${noun}${n === 1 ? '' : 's'}`;
