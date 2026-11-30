import { Injectable, inject } from '@angular/core';
import { Observable, forkJoin, map, of } from 'rxjs';
import { PlanYearApi } from './api/plan-year.api';
import { formatDate } from './labels';
import {
  Bundle, BundlePlan, CarrierRule, Cohort, ConfigRowValues, DataScope, DisabilityOption, ExcessOption, RowStatus, RuleSet,
  UploadResult, VoluntaryPlanType,
} from './models';

/**
 * Phase 04 screens as six groups of rows for the configuration table. The typed category APIs are read here and turned
 * into rows; each column's {@code json} is the request field the category API takes, so a form's values are sent as they
 * are. The column definitions live in the UI: the API sends data only.
 */
export type ConfigGroupKey = 'cohorts' | 'rule-sets' | 'carrier-rules' | 'bundles' | 'disability-options' | 'supplements';

export interface ConfigColumn {
  json: string;
  type: 'STRING' | 'LONG' | 'INT' | 'BOOLEAN' | 'DATE';
  required: boolean;
  maxLength?: number;
  /** The table a reference column points to; its options and names come from {@link configRefs}. */
  refTable?: string;
}

/**
 * The parent rows of a group or one of its parts. {@code dated} rows carry effective dates and follow the change rule
 * (BR-03); {@code changeable} false allows only add and remove; {@code uploadTarget} allows a CSV import.
 */
export interface ConfigPart {
  key: string;
  dated: boolean;
  changeable: boolean;
  uploadTarget?: 'bundle-plans';
  columns: ConfigColumn[];
}

/** A row of the table: its request fields by name, plus the dates and status of a dated row and the rows of each part. */
export type ConfigRow = Record<string, unknown> & { id: number; status?: RowStatus; effectiveDate?: string; endDate?: string };

export interface ConfigGroupView { group: ConfigGroupKey; rootEditable: boolean; root: ConfigPart; parts: ConfigPart[]; items: ConfigRow[]; }
export type ConfigViews = Partial<Record<ConfigGroupKey, ConfigGroupView>>;
export interface RefOption { value: string | number; label: string; }

const OPEN_END = '9999-12-31';
const text = (json: string, maxLength: number, required = false): ConfigColumn => ({ json, type: 'STRING', required, maxLength });
const flag = (json: string): ConfigColumn => ({ json, type: 'BOOLEAN', required: false });
const ref = (json: string, refTable: string, required = true): ConfigColumn => ({ json, type: refTable === 'benefit_type' ? 'STRING' : 'LONG', required, refTable });
const part = (key: string, columns: ConfigColumn[], dated: boolean, extra: Partial<ConfigPart> = {}): ConfigPart =>
  ({ key, columns, dated, changeable: true, ...extra });

const RULE_SET_ROOT = part('root', [ref('cohortId', 'cohort')], true, { changeable: false });

/** The column definitions of every group: its parent rows and its parts. */
const DEFS: Record<ConfigGroupKey, { rootEditable: boolean; root: ConfigPart; parts: ConfigPart[] }> = {
  cohorts: {
    rootEditable: true,
    root: part('root', [text('openEnrollmentQuarter', 8, true)], false),
    parts: [part('planYears', [{ json: 'startDate', type: 'DATE', required: true }, { json: 'endDate', type: 'DATE', required: true }], false)],
  },
  'rule-sets': {
    rootEditable: true,
    root: RULE_SET_ROOT,
    parts: [
      part('flags', [text('ruleKey', 255, true), flag('ruleValue'), text('description', 255)], true),
      part('configs', [text('configKey', 255, true), text('configValue', 255), text('description', 255)], true),
    ],
  },
  'carrier-rules': {
    rootEditable: true,
    root: part('root', [
      ref('offeringRuleSetId', 'offering_rule_set'), ref('offeringCarrierId', 'offering_carrier'), ref('benefitTypeCode', 'benefit_type'),
      text('rule', 255), text('restriction', 16), flag('isPlanDeselectionAvailable'), flag('isPrimaryCarrier'), text('hqStateCode', 4),
    ], true),
    parts: [part('primaries', [ref('primaryCarrierRuleId', 'carrier_rule')], false, { changeable: false })],
  },
  bundles: {
    rootEditable: true,
    root: part('root', [text('name', 255, true), text('bundleType', 255)], true),
    parts: [
      part('plans', [ref('offeringCarrierId', 'offering_carrier'), text('baseBenefitPlanCode', 32, true), ref('benefitTypeCode', 'benefit_type')], true,
        { uploadTarget: 'bundle-plans' }),
      part('quarters', [ref('cohortId', 'cohort'), ref('offeringRuleSetId', 'offering_rule_set')], true),
      part('naicsDefaults', [ref('cohortBundleId', 'cohort_bundle'), text('naicsCode', 80, true)], false),
      part('disabilityOptions', [ref('disabilityOptionId', 'disability_option')], false),
      part('defaultPlans', [ref('benefitTypeCode', 'benefit_type'), text('offeringBenefitPlanCode', 24, true)], false),
    ],
  },
  'disability-options': {
    rootEditable: true,
    root: part('root', [
      text('description', 255), text('region', 10), flag('isStandalone'), text('offeredGroupTypeCode', 10),
      { json: 'displaySequence', type: 'LONG', required: false },
    ], true),
    parts: [part('plans', [
      ref('benefitTypeCode', 'benefit_type'), text('offeringBenefitPlanCode', 24, true), text('description', 255), text('shortDescription', 255),
      flag('isEmployeePaid'), flag('isPrimaryPlan'), flag('isTaxFree'),
    ], false)],
  },
  supplements: {
    rootEditable: false,
    root: RULE_SET_ROOT,
    parts: [
      part('excessOptions', [text('optionCode', 20), text('excessOptionDescription', 255)], true),
      part('voluntaryPlanTypes', [ref('benefitTypeCode', 'benefit_type', false), text('description', 255), { json: 'displayOrder', type: 'INT', required: true }], true),
    ],
  },
};

const view = (group: ConfigGroupKey, items: ConfigRow[]): ConfigGroupView => ({ group, ...DEFS[group], items });

/** The dates and status of a dated row; the table shows an open end as 31 Dec 9999 like every dated row. */
const dates = (r: { effectiveFrom: string; effectiveTo?: string | null; status: RowStatus }) =>
  ({ effectiveDate: r.effectiveFrom, endDate: r.effectiveTo ?? OPEN_END, status: r.status });

// ---------- typed responses as rows

const cohortRows = (cohorts: Cohort[]): ConfigRow[] => cohorts.map((c) => ({
  id: c.id, openEnrollmentQuarter: c.quarter,
  planYears: c.planYears.map((y) => ({ id: y.id, startDate: y.startDate, endDate: y.endDate, status: y.status })),
}));

const ruleSetRows = (sets: RuleSet[]): ConfigRow[] => sets.map((s) => ({
  id: s.id, cohortId: s.cohort?.id, ...dates(s),
  flags: s.flags.map((f) => ({ id: f.id, ruleKey: f.key, ruleValue: f.value, description: f.description, ...dates(f) })),
  configs: s.configs.map((c) => ({ id: c.id, configKey: c.key, configValue: c.value, description: c.description, ...dates(c) })),
}));

const carrierRuleRows = (rules: CarrierRule[]): ConfigRow[] => rules.map((r) => ({
  id: r.id, offeringRuleSetId: r.ruleSet?.id, offeringCarrierId: r.carrier?.id, benefitTypeCode: r.benefitType?.code, rule: r.rule,
  restriction: r.restriction, isPlanDeselectionAvailable: r.planDeselectionAvailable, isPrimaryCarrier: r.primaryCarrier,
  hqStateCode: r.hqStateCode, ...dates(r),
  primaries: r.primaryCarriers.map((p) => ({ id: p.carrierRuleId, primaryCarrierRuleId: p.carrierRuleId })),
}));

const bundlePlanRows = (plans: BundlePlan[]): ConfigRow[] => plans.map((p) => ({
  id: p.id, offeringCarrierId: p.carrier?.id, baseBenefitPlanCode: p.basePlan.code, benefitTypeCode: p.benefitType?.code, ...dates(p),
}));

/** NAICS codes and default plans have no id of their own; the row id is their place in the list. */
const bundleRows = (bundles: Bundle[]): ConfigRow[] => bundles.map((b) => ({
  id: b.id, name: b.name, bundleType: b.type, planCount: b.planCount, ...dates(b),
  plans: [],
  quarters: b.quarters.map((q) => ({ id: q.id, cohortId: q.cohort?.id, offeringRuleSetId: q.ruleSet?.id, ...dates(q) })),
  naicsDefaults: b.quarters.flatMap((q) => q.naicsCodes.map((code) => ({ cohortBundleId: q.id, naicsCode: code })))
    .map((r, i) => ({ id: i + 1, ...r })),
  disabilityOptions: b.disabilityOptions.map((o) => ({ id: o.id, disabilityOptionId: o.id })),
  defaultPlans: b.defaultPlans.map((d, i) => ({ id: i + 1, benefitTypeCode: d.benefitType?.code, offeringBenefitPlanCode: d.plan?.code })),
}));

const optionRows = (options: DisabilityOption[]): ConfigRow[] => options.map((o) => ({
  id: o.id, description: o.description, region: o.region, isStandalone: o.standalone, offeredGroupTypeCode: o.offeredGroupTypeCode,
  displaySequence: o.displaySequence, ...dates(o),
  plans: o.plans.map((p) => ({
    id: p.id, benefitTypeCode: p.benefitType?.code, offeringBenefitPlanCode: p.plan?.code, description: p.description,
    shortDescription: p.shortDescription, isEmployeePaid: p.employeePaid, isPrimaryPlan: p.primaryPlan, isTaxFree: p.taxFree,
  })),
}));

const supplementRows = (sets: RuleSet[], excess: ExcessOption[], voluntary: VoluntaryPlanType[]): ConfigRow[] => sets.map((s) => ({
  id: s.id, cohortId: s.cohort?.id, ...dates(s),
  excessOptions: excess.filter((e) => e.ruleSet?.id === s.id)
    .map((e) => ({ id: e.id, optionCode: e.code, excessOptionDescription: e.description, ...dates(e) })),
  voluntaryPlanTypes: voluntary.filter((v) => v.ruleSet?.id === s.id)
    .map((v) => ({ id: v.id, benefitTypeCode: v.benefitType?.code, description: v.description, displayOrder: v.displayOrder, ...dates(v) })),
}));

/** The rows of one part of a parent row. */
export function partRows(item: ConfigRow, key: string): ConfigRow[] {
  const rows = item[key];
  return Array.isArray(rows) ? (rows as ConfigRow[]) : [];
}

/** The bundles group with the plans of one bundle filled in (plans are read for the open bundle only). */
export function withBundlePlans(bundles: ConfigGroupView, bundleId: number | null, plans: BundlePlan[]): ConfigGroupView {
  return { ...bundles, items: bundles.items.map((b) => (b.id === bundleId ? { ...b, plans: bundlePlanRows(plans) } : b)) };
}

/**
 * Names for the references between configuration rows, by referenced table, built from the groups already read
 * (a bundle's rule set, a carrier rule's primary, a NAICS default's bundle quarter).
 */
export function configRefs(views: ConfigViews, carriers: RefOption[], benefitTypes: RefOption[]): Record<string, RefOption[]> {
  const items = (g: ConfigGroupKey) => views[g]?.items ?? [];
  const carrierName = (id: unknown) => carriers.find((c) => c.value === id)?.label ?? `#${id}`;
  const quarterOf = (id: unknown) => items('cohorts').find((c) => c.id === id)?.['openEnrollmentQuarter'] ?? `#${id}`;
  return {
    offering_carrier: carriers,
    benefit_type: benefitTypes,
    cohort: items('cohorts').map((c) => ({ value: c.id, label: String(c['openEnrollmentQuarter']) })),
    offering_rule_set: items('rule-sets').map((r) => ({ value: r.id, label: `Rule set ${r.id} · ${quarterOf(r['cohortId'])}` })),
    carrier_rule: items('carrier-rules').map((r) => ({ value: r.id, label: `${carrierName(r['offeringCarrierId'])} · ${r['benefitTypeCode']}` })),
    bundle: items('bundles').map((b) => ({ value: b.id, label: String(b['name']) })),
    cohort_bundle: items('bundles').flatMap((b) => partRows(b, 'quarters').map((q) => ({ value: q.id, label: `${b['name']} · ${quarterOf(q['cohortId'])}` }))),
    disability_option: items('disability-options').map((d) => ({ value: d.id, label: String(d['description']) })),
  };
}

/** Formats a configuration cell: names for references, Yes/No for flags, days for dates. */
export function displayCell(refs: Record<string, RefOption[]>, column: ConfigColumn, value: unknown): string {
  if (value === null || value === undefined || value === '') return '—';
  if (column.type === 'BOOLEAN') return value ? 'Yes' : 'No';
  if (column.type === 'DATE') return formatDate(String(value));
  if (column.refTable) return refs[column.refTable]?.find((o) => o.value === value)?.label ?? String(value);
  return String(value);
}

/** A write on a group: the parent row (part null) or a row of one of its parts; {@code item} is the parent row. */
export interface ConfigWrite { group: ConfigGroupKey; part: ConfigPart | null; item: ConfigRow | null; row: ConfigRow | null; }

/** Reads the six groups from the category APIs and sends every write to the right category endpoint. */
@Injectable({ providedIn: 'root' })
export class ConfigGroups {
  private readonly api = inject(PlanYearApi);

  readAll(scope: DataScope): Observable<ConfigViews> {
    return forkJoin({
      cohorts: this.api.cohorts(scope),
      ruleSets: this.api.ruleSets(scope),
      carrierRules: this.api.carrierRules(scope),
      bundles: this.api.bundles(scope),
      options: this.api.disabilityOptions(scope),
      excess: this.api.excessOptions(scope),
      voluntary: this.api.voluntaryPlanTypes(scope),
    }).pipe(map((r) => ({
      cohorts: view('cohorts', cohortRows(r.cohorts)),
      'rule-sets': view('rule-sets', ruleSetRows(r.ruleSets)),
      'carrier-rules': view('carrier-rules', carrierRuleRows(r.carrierRules)),
      bundles: view('bundles', bundleRows(r.bundles)),
      'disability-options': view('disability-options', optionRows(r.options)),
      supplements: view('supplements', supplementRows(r.ruleSets, r.excess, r.voluntary)),
    })));
  }

  bundlePlans(bundleId: number, scope: DataScope) { return this.api.bundlePlans(bundleId, scope); }

  importBundlePlans(setupId: number, file: File): Observable<UploadResult> { return this.api.importBundlePlans(setupId, file); }

  /** Adds ({@code row} null) or changes a row; {@code body} holds the fields to send. */
  save(setupId: number, w: ConfigWrite, body: ConfigRowValues): Observable<unknown> {
    const a = this.api;
    const id = w.row?.id ?? 0;
    const parent = w.item?.id ?? 0;
    switch (`${w.group}/${w.part?.key ?? 'root'}`) {
      case 'cohorts/root': return w.row ? a.changeCohort(setupId, id, body) : a.createCohort(setupId, body);
      case 'cohorts/planYears': return w.row ? a.changePlanYear(setupId, parent, id, body) : a.addPlanYear(setupId, parent, body);
      case 'rule-sets/root': return a.createRuleSet(setupId, body);
      case 'rule-sets/flags': return w.row ? a.changeFlag(setupId, parent, id, body) : a.addFlag(setupId, parent, body);
      case 'rule-sets/configs': return w.row ? a.changeConfig(setupId, parent, id, body) : a.addConfig(setupId, parent, body);
      case 'carrier-rules/root': return w.row ? a.changeCarrierRule(setupId, id, body) : a.createCarrierRule(setupId, body);
      case 'carrier-rules/primaries': return this.setPrimaries(setupId, w, Number(body['primaryCarrierRuleId']));
      case 'bundles/root': return w.row ? a.changeBundle(setupId, id, body) : a.createBundle(setupId, body);
      case 'bundles/plans': return w.row ? a.changeBundlePlan(setupId, parent, id, body) : a.addBundlePlan(setupId, parent, body);
      case 'bundles/quarters': return w.row ? a.changeQuarter(setupId, parent, id, body) : a.addQuarter(setupId, parent, body);
      case 'bundles/naicsDefaults': return this.setNaics(setupId, w, body);
      case 'bundles/disabilityOptions': return this.setOptions(setupId, w, Number(body['disabilityOptionId'] ?? w.row?.['disabilityOptionId']));
      case 'bundles/defaultPlans': return this.setDefaults(setupId, w, body);
      case 'disability-options/root': return w.row ? a.changeOption(setupId, id, body) : a.createOption(setupId, body);
      case 'disability-options/plans': return w.row ? a.changeOptionPlan(setupId, parent, id, body) : a.addOptionPlan(setupId, parent, body);
      case 'supplements/excessOptions': return w.row ? a.changeExcessOption(setupId, id, body)
        : a.createExcessOption(setupId, { ...body, offeringRuleSetId: parent });
      case 'supplements/voluntaryPlanTypes': return w.row ? a.changeVoluntaryPlanType(setupId, id, body)
        : a.createVoluntaryPlanType(setupId, { ...body, offeringRuleSetId: parent });
      default: return of(null);
    }
  }

  /** Takes a row out of the new plan year: a row already in effect ends the day before it starts, a newer row is deleted. */
  remove(setupId: number, w: ConfigWrite): Observable<unknown> {
    const a = this.api;
    const id = w.row?.id ?? 0;
    const parent = w.item?.id ?? 0;
    switch (`${w.group}/${w.part?.key ?? 'root'}`) {
      case 'cohorts/root': return a.removeCohort(setupId, id);
      case 'cohorts/planYears': return a.removePlanYear(setupId, parent, id);
      case 'rule-sets/root': return a.removeRuleSet(setupId, id);
      case 'rule-sets/flags': return a.removeFlag(setupId, parent, id);
      case 'rule-sets/configs': return a.removeConfig(setupId, parent, id);
      case 'carrier-rules/root': return a.removeCarrierRule(setupId, id);
      case 'carrier-rules/primaries': return this.setPrimaries(setupId, w, null);
      case 'bundles/root': return a.removeBundle(setupId, id);
      case 'bundles/plans': return a.removeBundlePlan(setupId, parent, id);
      case 'bundles/quarters': return a.removeQuarter(setupId, parent, id);
      case 'bundles/naicsDefaults': return this.setNaics(setupId, w, null);
      case 'bundles/disabilityOptions': return this.setOptions(setupId, w, null);
      case 'bundles/defaultPlans': return this.setDefaults(setupId, w, null);
      case 'disability-options/root': return a.removeOption(setupId, id);
      case 'disability-options/plans': return a.removeOptionPlan(setupId, parent, id);
      case 'supplements/excessOptions': return a.removeExcessOption(setupId, id);
      case 'supplements/voluntaryPlanTypes': return a.removeVoluntaryPlanType(setupId, id);
      default: return of(null);
    }
  }

  // ---------- whole sets: the part's rows without the changed row, plus its new value

  /** The other rows of the part: every row except the one being changed or removed. */
  private others(w: ConfigWrite): ConfigRow[] {
    return partRows(w.item ?? { id: 0 }, w.part?.key ?? '').filter((r) => r.id !== w.row?.id);
  }

  private setPrimaries(setupId: number, w: ConfigWrite, added: number | null) {
    const ids = this.others(w).map((r) => Number(r['primaryCarrierRuleId']));
    return this.api.setPrimaryCarriers(setupId, w.item?.id ?? 0, added === null ? ids : [...ids, added]);
  }

  private setOptions(setupId: number, w: ConfigWrite, added: number | null) {
    const ids = this.others(w).map((r) => Number(r['disabilityOptionId']));
    return this.api.setDisabilityOptions(setupId, w.item?.id ?? 0, added === null ? ids : [...ids, added]);
  }

  /** NAICS codes belong to one quarter of the bundle: the set of that quarter is sent. */
  private setNaics(setupId: number, w: ConfigWrite, body: ConfigRowValues | null) {
    const quarterId = Number(body?.['cohortBundleId'] ?? w.row?.['cohortBundleId']);
    const codes = this.others(w).filter((r) => r['cohortBundleId'] === quarterId).map((r) => String(r['naicsCode']));
    const added = body ? String(body['naicsCode'] ?? w.row?.['naicsCode'] ?? '') : null;
    return this.api.setNaicsCodes(setupId, w.item?.id ?? 0, quarterId, added ? [...codes, added] : codes);
  }

  private setDefaults(setupId: number, w: ConfigWrite, body: ConfigRowValues | null) {
    const plans = this.others(w).map((r) => ({ benefitTypeCode: String(r['benefitTypeCode']), offeringBenefitPlanCode: String(r['offeringBenefitPlanCode']) }));
    if (body) {
      plans.push({
        benefitTypeCode: String(body['benefitTypeCode'] ?? w.row?.['benefitTypeCode']),
        offeringBenefitPlanCode: String(body['offeringBenefitPlanCode'] ?? w.row?.['offeringBenefitPlanCode']),
      });
    }
    return this.api.setDefaultPlans(setupId, w.item?.id ?? 0, plans);
  }
}
