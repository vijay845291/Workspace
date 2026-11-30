import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { map, of, switchMap } from 'rxjs';
import { BenefitTypeApi } from '../../core/api/benefit-type.api';
import { CarrierApi } from '../../core/api/carrier.api';
import { PlanYearApi } from '../../core/api/plan-year.api';
import { ValidationApi } from '../../core/api/validation.api';
import { calls } from '../../core/calls';
import {
  ConfigColumn, ConfigGroupKey, ConfigGroups, ConfigPart, ConfigRow, ConfigViews, RefOption, configRefs, displayCell, withBundlePlans,
} from '../../core/config-groups';
import { CONFIG_GROUPS, ConfigGroupDef, configGroup } from '../../core/labels';
import { BundlePlan, CheckResult, ConfigRowValues, RunSummary, UploadResult } from '../../core/models';
import { Toasts } from '../../core/toast';
import { PartAction, PartUpload } from '../../shared/config-group';
import { SetupFacade } from './setup.facade';

/** A configuration screen tab: its row count, locked until the cohort's new plan year exists, with its validation issues. */
export interface GroupTab { key: ConfigGroupKey; title: string; count: number | null; lockedReason: string | null; issues: number; issueTone: 'red' | 'amber'; }

const COHORTS = CONFIG_GROUPS[0];
const NEEDS_PLAN_YEAR = "Add the cohort's new plan year first";
const FAILING: CheckResult['result'][] = ['FAIL', 'ERROR'];
const ISSUES: CheckResult['result'][] = [...FAILING, 'WARN'];

/**
 * Phase 04 plan-year configuration (FR-15..19, BR-03): six screens over the category APIs (cohort, rules, bundle,
 * life-disability, supplements). All six are read together, so every tab shows its count and every reference between
 * them has its options; the plans of a bundle are read when the bundle is opened. Every row of every date is listed with
 * its status.
 */
@Injectable()
export class PlanYearFacade {
  private readonly groups = inject(ConfigGroups);
  private readonly planYearApi = inject(PlanYearApi);
  private readonly carrierApi = inject(CarrierApi);
  private readonly benefitTypeApi = inject(BenefitTypeApi);
  private readonly validationApi = inject(ValidationApi);
  private readonly setup = inject(SetupFacade);
  private readonly toasts = inject(Toasts);
  private readonly call = calls();

  private readonly views = signal<ConfigViews>({});
  private readonly bundlePlans = signal<{ bundleId: number; plans: BundlePlan[] } | null>(null);
  private readonly carriers = signal<RefOption[]>([]);
  private readonly benefitTypes = signal<RefOption[]>([]);
  private readonly latestChecks = signal<CheckResult[]>([]);
  private readonly requestedGroup = signal<string | null>(null);
  readonly selectedId = signal<number | null>(null);
  readonly uploadResult = signal<UploadResult | null>(null);

  readonly canEdit = computed(() => this.setup.editable('P04'));
  readonly readOnlyReason = computed(() => this.setup.readOnlyReason('P04'));
  readonly planYearStart = computed(() => this.setup.setup()?.planYearStart ?? '');
  readonly planYearEnd = computed(() => this.setup.setup()?.planYearEnd ?? '');
  readonly quarter = computed(() => this.setup.setup()?.quarter ?? '');
  readonly loaded = computed(() => !!this.views().cohorts);

  /** The setup's cohort (the cohort read is limited to the setup's quarter). */
  readonly cohort = computed(() => this.views().cohorts?.items[0] ?? null);
  /** FR-16, rule COH-02: the cohort needs a plan year from the first day of the new plan year before anything else. */
  readonly planYearMissing = computed(() => {
    if (!this.loaded()) return false;
    const years = this.cohort()?.['planYears'];
    return !(Array.isArray(years) && years.some((y: ConfigRow) => y['startDate'] === this.planYearStart()));
  });

  readonly tabs = computed<GroupTab[]>(() => {
    const issues = this.latestChecks().filter((c) => ISSUES.includes(c.result));
    const views = this.views();
    return CONFIG_GROUPS.map((g) => {
      const mine = issues.filter((c) => g.rulePrefixes.includes(c.checkId.slice(0, 3)));
      return {
        key: g.key,
        title: g.title,
        count: views[g.key]?.items.length ?? null,
        lockedReason: g === COHORTS || !this.planYearMissing() ? null : NEEDS_PLAN_YEAR,
        issues: mine.length,
        issueTone: mine.some((c) => FAILING.includes(c.result)) ? 'red' : 'amber',
      };
    });
  });
  /** The requested screen when it is open, otherwise Cohorts. */
  readonly group = computed<ConfigGroupDef>(() => {
    const open = this.tabs().find((t) => t.key === this.requestedGroup() && !t.lockedReason);
    return configGroup(open?.key) ?? COHORTS;
  });
  /** The open bundle: the one chosen, else the first. */
  private readonly openBundleId = computed(() => {
    const items = this.views().bundles?.items ?? [];
    return (items.find((b) => b.id === this.selectedId()) ?? items[0])?.id ?? null;
  });
  readonly view = computed(() => {
    const v = this.views()[this.group().key] ?? null;
    const plans = this.bundlePlans();
    return v && v.group === 'bundles' && plans ? withBundlePlans(v, plans.bundleId, plans.plans) : v;
  });

  /** Options for references, by referenced table, built from the groups already read. */
  private readonly refs = computed(() => configRefs(this.views(), this.carriers(), this.benefitTypes()));

  /** Formats a cell for every screen: names for references, Yes/No for flags, days for dates. */
  readonly display = (column: ConfigColumn, value: unknown): string => displayCell(this.refs(), column, value);

  constructor() {
    effect(() => {
      this.setup.version();
      const id = this.setup.id();
      if (id) untracked(() => this.loadViews(id));
    });
    effect(() => {
      this.setup.version();
      const id = this.setup.id();
      if (id) untracked(() => {
        this.loadReferenceLists(id);
        this.loadLatestChecks(id);
      });
    });
    effect(() => {
      this.setup.version();
      const id = this.setup.id();
      const bundleId = this.group().key === 'bundles' ? this.openBundleId() : null;
      if (id && bundleId) untracked(() => this.call(this.groups.bundlePlans(bundleId, { setupId: id }), (plans) => this.bundlePlans.set({ bundleId, plans })));
    });
  }

  /** The screen from the URL; an unknown or locked screen falls back to Cohorts. */
  select(group: string | null) {
    if (group !== this.requestedGroup()) {
      this.uploadResult.set(null);
      this.selectedId.set(null);
    }
    this.requestedGroup.set(group);
  }

  optionsOf(column: ConfigColumn): RefOption[] | null {
    return column.refTable ? this.refs()[column.refTable] ?? [] : null;
  }

  /** The form fields of a part or of the parent rows. */
  columnsOf(part: ConfigPart | null): ConfigColumn[] {
    return (part ?? this.view()?.root)?.columns ?? [];
  }

  /** Sends only the fields that changed (all filled fields when adding). */
  save(action: PartAction, values: ConfigRowValues, then: () => void) {
    const { part, row } = action;
    const body: ConfigRowValues = {};
    this.columnsOf(part).forEach((c) => {
      const v = values[c.json];
      if (!row ? v !== null && v !== '' : v !== row[c.json]) body[c.json] = v === '' ? null : v;
    });
    const dated = (part ?? this.view()?.root)?.dated;
    this.call(this.groups.save(this.setup.id(), this.write(action), body), () => {
      this.toasts.success(row ? 'Record changed' : 'Record added', dated ? 'Effective from the first day of the new plan year.' : undefined);
      this.setup.changed();
      then();
    });
  }

  /** A row already in effect ends the day before the new plan year starts. */
  end(action: PartAction) {
    if (!action.row) return;
    this.call(this.groups.remove(this.setup.id(), this.write(action)), () => {
      this.toasts.success('Record ends the day before the new plan year starts');
      this.setup.changed();
    });
  }

  /** A row that starts with the new plan year, or an undated row, is deleted. */
  remove(action: PartAction) {
    if (!action.row) return;
    this.call(this.groups.remove(this.setup.id(), this.write(action)), () => {
      this.toasts.success('Record deleted');
      this.setup.changed();
    });
  }

  upload(u: PartUpload) {
    if (u.part.uploadTarget !== 'bundle-plans') return;
    this.call(this.groups.importBundlePlans(this.setup.id(), u.file), (r) => {
      this.uploadResult.set(r);
      this.toasts.success('Upload processed', `${r.accepted} accepted · ${r.skipped} skipped · ${r.rejected} rejected`);
      this.setup.changed();
    });
  }

  /** FR-16: creates the quarter's cohort when it has none, then hands back the cohort id for its new plan year. */
  withCohort(then: (cohortId: number) => void) {
    const existing = this.cohort();
    if (existing) {
      then(existing.id);
      return;
    }
    this.call(this.planYearApi.createCohort(this.setup.id(), { openEnrollmentQuarter: this.quarter() }), (c) => {
      this.setup.changed();
      then(c.id);
    });
  }

  /** The write for an action: the parent row comes from the open screen. */
  private write(action: PartAction) {
    const item = action.parentId === null ? null : this.view()?.items.find((i) => i.id === action.parentId) ?? null;
    return { group: this.group().key, part: action.part, item, row: action.row };
  }

  private loadViews(id: number) {
    this.call(this.groups.readAll({ setupId: id }), (v) => this.views.set(v));
  }

  private loadReferenceLists(id: number) {
    this.call(this.carrierApi.list({ setupId: id }), (cs) => this.carriers.set(cs.map((c) => ({ value: c.id, label: c.name }))));
    this.call(this.benefitTypeApi.list(), (ts) => this.benefitTypes.set(ts.map((t) => ({ value: t.code, label: `${t.code} – ${t.name}` }))));
  }

  private loadLatestChecks(id: number) {
    const checks = this.validationApi.runs(id).pipe(
      switchMap((runs) => {
        const latest = latestOf(runs);
        return latest ? this.validationApi.detail(latest.id).pipe(map((d) => d.report.checks)) : of<CheckResult[]>([]);
      }),
    );
    this.call(checks, (c) => this.latestChecks.set(c));
  }
}

function latestOf(runs: RunSummary[]): RunSummary | null {
  return runs.reduce<RunSummary | null>((latest, r) => (!latest || r.startedAt > latest.startedAt ? r : latest), null);
}
