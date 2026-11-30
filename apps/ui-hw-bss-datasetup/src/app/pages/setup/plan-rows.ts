import { GoingAwayEntry, SetupPlan } from '../../core/models';
import { TileTone } from '../../shared/summary-tiles';
import { WorkColumn, WorkRow, orNone } from '../../shared/table/work-grid.model';

/** The views of the Phase 03 work screen; each summary tile sets one (design 4.3). */
export type PlanView = 'UNRESOLVED' | 'GOING' | 'RENAMED' | 'NEW' | 'CONTINUING' | 'BASE' | 'CHANGED' | 'ALL';

/** What a selected plan can take in bulk. */
export type PlanKind = 'new' | 'going' | 'continuing';

/** Lookups the row adapter needs, built once per load. */
export interface PlanContext {
  going: ReadonlyMap<string, GoingAwayEntry>;
  carrierNames: ReadonlyMap<number, string>;
  typeNames: ReadonlyMap<string, string>;
  /** The last day of the current plan year, formatted ("31 Dec 2026"): confirmed going-away plans end then (BR-02, D-27). */
  lastDay: string;
  /** The plan-year start date, formatted ("1 Jan 2027"). */
  start: string;
}

export const isUnresolved = (p: SetupPlan) => p.classification === 'NEW' && !p.offeringCarrierId;
const isGoing = (p: SetupPlan, ctx: PlanContext) => ctx.going.has(p.code);
/** BR-15 (DD-5 a): BPL now sends the plan under another BPL carrier; it keeps its offering carrier. */
export const carrierChanged = (p: SetupPlan, ctx: PlanContext) => !!p.previousBplCarrier && !isGoing(p, ctx);

interface ViewSpec { label: string; test: (p: SetupPlan, ctx: PlanContext) => boolean; }

/** Strategy per view: its label and which plans it holds. */
export const VIEWS: Record<PlanView, ViewSpec> = {
  UNRESOLVED: { label: 'Unresolved', test: isUnresolved },
  GOING: { label: 'Going away', test: isGoing },
  RENAMED: { label: 'Renamed', test: (p, ctx) => p.classification === 'CONTINUING_RENAMED' && !isGoing(p, ctx) },
  NEW: { label: 'New', test: (p) => p.classification === 'NEW' },
  CONTINUING: { label: 'Continuing', test: (p, ctx) => p.classification === 'CONTINUING' && !isGoing(p, ctx) },
  BASE: { label: 'Base mappings', test: (p) => p.classification === 'NEW' },
  CHANGED: { label: 'Carrier changed', test: carrierChanged },
  ALL: { label: 'All plans', test: () => true },
};

export const isPlanView = (id: string): id is PlanView => id in VIEWS;

/** Views that become the default, in order, when they hold plans (Going away only while a decision is pending). */
export const DEFAULT_ORDER: readonly PlanView[] = ['UNRESOLVED', 'GOING', 'RENAMED', 'NEW'];

export function kindOf(p: SetupPlan, ctx: PlanContext): PlanKind {
  if (isGoing(p, ctx)) return 'going';
  return p.classification === 'NEW' ? 'new' : 'continuing';
}

export const KIND_LABEL: Record<PlanKind, string> = { new: 'new plans', going: 'going-away plans', continuing: 'continuing or renamed plans' };

const DECISION: Record<GoingAwayEntry['decision'], [string, string]> = {
  PENDING: ['Pending', 'amber'], CONFIRMED: ['Confirmed', 'grey'], KEPT: ['Kept', 'green'],
};

function statusOf(p: SetupPlan, ctx: PlanContext): [string, string] {
  if (isGoing(p, ctx)) return ['Going away', 'amber'];
  if (isUnresolved(p)) return ['Unresolved', 'red'];
  if (p.classification === 'NEW') return ['New', 'grey'];
  if (p.classification === 'CONTINUING_RENAMED') return ['Renamed', 'blue'];
  if (carrierChanged(p, ctx)) return ['Carrier changed', 'amber'];
  return ['Continuing', 'grey'];
}

const regionTags = (p: SetupPlan) => (p.regions ?? []).map((r) => (r.subRegion ? `${r.region} ${r.subRegion}` : r.region));

/** Adapter: a plan as a work-grid row, with every column of every view, so a view change needs no new rows. */
export function toPlanRow(p: SetupPlan, ctx: PlanContext): WorkRow {
  const entry = ctx.going.get(p.code);
  const [status, statusTone] = statusOf(p, ctx);
  const [decision, decisionTone] = entry ? DECISION[entry.decision] : ['', ''];
  return {
    id: p.code,
    cells: {
      code: p.code,
      name: p.name,
      newName: p.newName ? `→ ${p.newName}` : '',
      benefitType: ctx.typeNames.get(p.benefitTypeCode) ?? p.benefitTypeCode,
      carrier: orNone(p.offeringCarrierId ? ctx.carrierNames.get(p.offeringCarrierId) ?? `#${p.offeringCarrierId}` : ''),
      region: regionTags(p),
      status,
      decision,
      ends: entry?.decision === 'CONFIRMED' ? ctx.lastDay : '',
      source: entry ? (entry.source === 'MANUAL' ? 'Ended manually' : 'No longer in BPL') : '',
      reason: entry?.reason ?? '',
      decidedBy: entry?.decidedBy ?? '—',
      baseCode: p.baseMapping?.basePlanCode ?? '',
      baseDesc: p.baseMapping?.basePlanDescription ?? '',
      offerDesc: p.baseMapping?.offeringPlanDescription ?? '',
      change: p.previousBplCarrier ? `${p.previousBplCarrier} → ${p.bplCarrier ?? ''}` : '',
    },
    tones: { status: statusTone, decision: decisionTone },
  };
}

/** The approved columns: Plan ID, Name, Benefit type, Offering carrier, Region, Status, then the view's own columns. */
export function columnsOf(view: PlanView, ctx: Pick<PlanContext, 'start'>): WorkColumn[] {
  const common: WorkColumn[] = [
    { key: 'code', label: 'Plan ID', cell: 'code', filter: 'text' },
    { key: 'name', label: view === 'RENAMED' ? 'Current name' : 'Name', cell: 'long', filter: 'text' },
    { key: 'benefitType', label: 'Benefit type', filter: 'values' },
    { key: 'carrier', label: 'Offering carrier', cell: 'template', filter: 'values' },
    { key: 'region', label: 'Region', cell: 'tags', filter: 'text' },
  ];
  const status: WorkColumn = view === 'GOING'
    ? { key: 'decision', label: 'Decision', cell: 'chip', filter: 'values' }
    : { key: 'status', label: 'Status', cell: 'chip', filter: 'values' };
  return [...common, status, ...EXTRA[view](ctx.start)];
}

const baseCode: WorkColumn = { key: 'baseCode', label: 'Base plan code', cell: 'code', filter: 'text' };
const EXTRA: Record<PlanView, (start: string) => WorkColumn[]> = {
  UNRESOLVED: () => [baseCode, { key: 'baseDesc', label: 'Base description', cell: 'long', filter: 'text' }],
  NEW: () => [baseCode, { key: 'baseDesc', label: 'Base description', cell: 'long', filter: 'text' }],
  BASE: () => [
    baseCode,
    { key: 'baseDesc', label: 'Base plan description', cell: 'long', filter: 'text' },
    { key: 'offerDesc', label: 'Offering plan description', cell: 'long', filter: 'text' },
  ],
  // "Ends on" next to Decision, so it is visible without scrolling (user request, D-27).
  GOING: () => [
    { key: 'ends', label: 'Ends on', cell: 'template', sortable: false },
    { key: 'source', label: 'Source', filter: 'values' },
    { key: 'reason', label: 'Reason', cell: 'long', filter: 'text' },
    { key: 'decidedBy', label: 'Decided by', filter: 'values' },
  ],
  RENAMED: (start) => [{ key: 'newName', label: `New name (from ${start})`, cell: 'long', filter: 'text' }],
  CHANGED: () => [{ key: 'change', label: 'BPL carrier change', filter: 'values' }],
  CONTINUING: () => [],
  ALL: () => [],
};

/** The summary tiles, in the approved order, with their counts from the loaded plan list. */
export function tilesOf(plans: readonly SetupPlan[], ctx: PlanContext): { id: PlanView; label: string; count: number; sub: string; tone: TileTone }[] {
  const count = (v: PlanView) => plans.filter((p) => VIEWS[v].test(p, ctx)).length;
  const unresolved = count('UNRESOLVED');
  const pending = [...ctx.going.values()].filter((g) => g.decision === 'PENDING').length;
  const changed = count('CHANGED');
  return [
    { id: 'UNRESOLVED', label: 'Unresolved', count: unresolved, sub: unresolved ? 'need a carrier' : 'every new plan has a carrier', tone: unresolved ? 'red' : 'muted' },
    { id: 'GOING', label: 'Going away', count: ctx.going.size, sub: `${pending ? `${pending} to decide` : 'all decided'} · end ${ctx.lastDay}`, tone: pending ? 'amber' : 'muted' },
    { id: 'RENAMED', label: 'Renamed', count: count('RENAMED'), sub: `new names from ${ctx.start}`, tone: 'blue' },
    { id: 'NEW', label: 'New', count: count('NEW'), sub: `${unresolved} without a carrier`, tone: '' },
    { id: 'CONTINUING', label: 'Continuing', count: count('CONTINUING'), sub: 'nothing to do', tone: 'muted' },
    { id: 'BASE', label: 'Base mappings', count: count('BASE'), sub: 'base plans of the new plans', tone: 'blue' },
    { id: 'CHANGED', label: 'Carrier changed', count: changed, sub: 'keep their current carrier (warning)', tone: changed ? 'amber' : 'muted' },
  ];
}
