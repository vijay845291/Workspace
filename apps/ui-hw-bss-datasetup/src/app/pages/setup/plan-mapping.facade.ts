import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { Observable, forkJoin } from 'rxjs';
import { BenefitTypeApi } from '../../core/api/benefit-type.api';
import { CarrierApi } from '../../core/api/carrier.api';
import { PlanMappingApi } from '../../core/api/plan-mapping.api';
import { calls } from '../../core/calls';
import { dayBefore, formatDate, plural } from '../../core/labels';
import {
  BaseMappingBulkChange, BenefitType, ContinuingPlan, Decision, GoingAwayEntry, GoingAwayPlan, NewPlan, OfferingCarrier, PlanChange, SetupPlan,
  UploadResult,
} from '../../core/models';
import { Toasts } from '../../core/toast';
import { SummaryTile } from '../../shared/summary-tiles';
import { Filters, Sort } from '../../shared/table/table.model';
import { OuterChip, WorkRow, visibleRows } from '../../shared/table/work-grid.model';
import { DEFAULT_ORDER, KIND_LABEL, PlanContext, PlanKind, PlanView, VIEWS, columnsOf, kindOf, tilesOf, toPlanRow } from './plan-rows';
import { SetupFacade } from './setup.facade';

/** A filter set by a blocker-panel link: exactly the plans a rule names. */
export interface RuleFilter { checkId: string; codes: ReadonlySet<string>; }
export interface Count { name: string; count: number; }

/** What the selection allows, by the kinds of the selected plans (design 4.3, bulk bar). */
export type BulkSelection =
  | { kind: 'none' }
  | { kind: 'new'; codes: string[]; bplCarriers: Count[]; carriers: OfferingCarrier[] }
  | { kind: 'going'; codes: string[]; allManual: boolean }
  | { kind: 'continuing'; codes: string[] }
  | { kind: 'mixed'; codes: string[]; kinds: (Count & { kind: PlanKind })[] };

export const PAGE_SIZES = [25, 50, 100] as const;
const examples = 5;

/** The work list: one row per plan, from the new, continuing and going-away lists of the setup. */
function newRow(p: NewPlan): SetupPlan {
  return {
    code: p.code, name: p.name, classification: 'NEW', benefitTypeCode: p.benefitType.code, situs: p.situs,
    offeringCarrierId: p.carrier?.id ?? null, carrier: p.carrier, planCategoryCode: p.category, widelyAvailable: p.widelyAvailable,
    bundleExclusive: p.bundleExclusive, associatedPlanCode: p.associatedPlanCode, effectiveDate: p.effectiveFrom, status: p.status,
    bplCarrier: p.bplCarrier, suggestionSource: p.carrierSource, regions: p.regions,
    baseMapping: p.basePlan
      ? { basePlanCode: p.basePlan.code, basePlanDescription: p.basePlan.description, offeringPlanDescription: p.basePlan.offeringPlanDescription }
      : null,
  };
}
function continuingRow(p: ContinuingPlan): SetupPlan {
  return {
    code: p.code, name: p.name, classification: p.newName ? 'CONTINUING_RENAMED' : 'CONTINUING', benefitTypeCode: p.benefitType.code,
    situs: p.situs, offeringCarrierId: p.carrier?.id ?? null, carrier: p.carrier, effectiveDate: p.effectiveFrom, newName: p.newName,
    bplCarrier: p.bplCarrier, previousBplCarrier: p.previousBplCarrier,
  };
}
function goingRow(p: GoingAwayPlan): SetupPlan {
  return {
    code: p.code, name: p.name ?? p.code, classification: 'GOING_AWAY', benefitTypeCode: p.benefitType?.code ?? '', situs: '',
    offeringCarrierId: p.carrier?.id ?? null, carrier: p.carrier, effectiveDate: '',
  };
}
const entryOf = (p: GoingAwayPlan): GoingAwayEntry =>
  ({ planCode: p.code, source: p.source, decision: p.decision, reason: p.reason, decidedBy: p.decidedBy, decidedAt: p.decidedAt });

/**
 * Phase 03 plan mapping (FR-10 to FR-13): the new, continuing and going-away plans of the setup (every page, DD-8) as
 * one work list, and the carriers; the work screen's view, filters, selection and bulk actions. Every bulk write is one request,
 * all or nothing; a refusal names the plans (problemInterceptor) and the list is read again.
 */
@Injectable()
export class PlanMappingFacade {
  private readonly planApi = inject(PlanMappingApi);
  private readonly carrierApi = inject(CarrierApi);
  private readonly benefitTypeApi = inject(BenefitTypeApi);
  private readonly setup = inject(SetupFacade);
  private readonly toasts = inject(Toasts);
  private readonly call = calls();

  readonly plans = signal<SetupPlan[]>([]);
  readonly goingAway = signal<GoingAwayEntry[]>([]);
  readonly carriers = signal<OfferingCarrier[]>([]);
  private readonly benefitTypes = signal<BenefitType[]>([]);
  readonly loaded = signal(false);
  readonly baseResult = signal<UploadResult | null>(null);
  readonly busy = signal(false);

  readonly view = signal<PlanView>('ALL');
  /** The default view is chosen once, on the first load; later reloads keep the view the user works in. */
  private viewChosen = false;
  readonly query = signal('');
  readonly rule = signal<RuleFilter | null>(null);
  readonly filters = signal<Filters>({});
  readonly sort = signal<Sort | null>(null);
  readonly page = signal(0);
  readonly pageSize = signal<number>(50);
  /** Selected plan codes; kept across paging, sorting, filtering and view changes. */
  readonly selected = signal<ReadonlySet<string>>(new Set());

  readonly checks = computed(() => this.setup.checks().P03);
  readonly canEdit = computed(() => this.setup.editable('P03'));
  readonly readOnlyReason = computed(() => this.setup.readOnlyReason('P03'));
  readonly setupId = computed(() => this.setup.id());
  readonly startLabel = computed(() => formatDate(this.setup.setup()?.planYearStart));
  readonly lastDayLabel = computed(() => formatDate(dayBefore(this.setup.setup()?.planYearStart)));

  readonly planByCode = computed(() => new Map(this.plans().map((p) => [p.code, p])));
  private readonly carriersByBpl = computed(() => {
    const byBpl = new Map<string, OfferingCarrier[]>();
    this.carriers().forEach((c) => byBpl.set(c.bplCarrier, [...(byBpl.get(c.bplCarrier) ?? []), c]));
    return byBpl;
  });
  readonly context = computed<PlanContext>(() => ({
    going: new Map(this.goingAway().map((g) => [g.planCode, g])),
    carrierNames: new Map(this.carriers().map((c) => [c.id, c.name])),
    typeNames: new Map(this.benefitTypes().map((t) => [t.code, t.name])),
    lastDay: this.lastDayLabel(),
    start: this.startLabel(),
  }));
  private readonly rowByCode = computed(() => {
    const ctx = this.context();
    return new Map(this.plans().map((p) => [p.code, toPlanRow(p, ctx)]));
  });

  readonly tiles = computed<SummaryTile[]>(() => tilesOf(this.plans(), this.context()));
  readonly columns = computed(() => columnsOf(this.view(), this.context()));
  readonly viewLabel = computed(() => VIEWS[this.view()].label);
  /** Plans of the view after the rule chip and the search box; the header filters work on these. */
  private readonly outerPlans = computed(() => {
    const ctx = this.context();
    const test = VIEWS[this.view()].test;
    const rule = this.rule();
    const q = this.query().trim().toLowerCase();
    return this.plans().filter((p) => test(p, ctx) && (!rule || rule.codes.has(p.code))
      && (!q || p.code.toLowerCase().includes(q) || p.name.toLowerCase().includes(q) || (p.newName ?? '').toLowerCase().includes(q)));
  });
  readonly source = computed<WorkRow[]>(() => {
    const rows = this.rowByCode();
    return this.outerPlans().flatMap((p) => rows.get(p.code) ?? []);
  });
  readonly rows = computed(() => visibleRows(this.source(), this.filters(), this.sort()));
  readonly outerFiltered = computed(() => !!this.rule() || !!this.query().trim());
  readonly chips = computed<OuterChip[]>(() => {
    const r = this.rule();
    return r ? [{ key: 'rule', label: `${r.checkId}: ${r.codes.size} plan${r.codes.size === 1 ? '' : 's'}` }] : [];
  });

  /** "Select all of BPL carrier": the BPL carriers of the rows shown, with counts. */
  readonly bplOptions = computed<Count[]>(() => {
    const counts = new Map<string, number>();
    this.rows().forEach((r) => {
      const bpl = this.planByCode().get(r.id)?.bplCarrier;
      if (bpl) counts.set(bpl, (counts.get(bpl) ?? 0) + 1);
    });
    return [...counts].map(([name, count]) => ({ name, count })).sort((a, b) => a.name.localeCompare(b.name));
  });

  /** Selected plans outside the rows shown ("12 selected (3 not in this view)"). */
  readonly hiddenSelected = computed(() => {
    const shown = new Set(this.rows().map((r) => r.id));
    return [...this.selected()].filter((c) => !shown.has(c)).length;
  });

  readonly selection = computed<BulkSelection>(() => {
    const ctx = this.context();
    const plans = [...this.selected()].flatMap((c) => this.planByCode().get(c) ?? []);
    if (!plans.length) return { kind: 'none' };
    const codes = plans.map((p) => p.code);
    const kinds = countBy(plans, (p) => kindOf(p, ctx));
    if (kinds.size > 1) {
      return { kind: 'mixed', codes, kinds: [...kinds].map(([kind, count]) => ({ kind, name: KIND_LABEL[kind], count })) };
    }
    const [only] = kinds.keys();
    if (only === 'going') return { kind: 'going', codes, allManual: plans.every((p) => ctx.going.get(p.code)?.source === 'MANUAL') };
    if (only === 'continuing') return { kind: 'continuing', codes };
    const bplCarriers = [...countBy(plans, (p) => p.bplCarrier ?? '')].map(([name, count]) => ({ name, count })).sort((a, b) => b.count - a.count);
    return { kind: 'new', codes, bplCarriers, carriers: bplCarriers.length === 1 ? this.carriersFor(bplCarriers[0].name) : [] };
  });

  constructor() {
    effect(() => {
      this.setup.version();
      const id = this.setup.id();
      if (id) untracked(() => this.load(id));
    });
    effect(() => {
      const id = this.setup.id();
      if (id) untracked(() => this.setup.runChecks('P03'));
    });
  }

  private load(id: number) {
    const lists = forkJoin({ fresh: this.planApi.allNew(id), continuing: this.planApi.allContinuing(id), going: this.planApi.allGoingAway(id) });
    this.call(lists, ({ fresh, continuing, going }) => {
      this.goingAway.set(going.map(entryOf));
      this.plans.set([...fresh.map(newRow), ...continuing.map(continuingRow), ...going.map(goingRow)].sort((a, b) => a.code.localeCompare(b.code)));
      this.loaded.set(true);
      if (!this.viewChosen) {
        this.viewChosen = true;
        this.view.set(this.defaultView());
      }
    });
    this.call(this.carrierApi.list({ setupId: id }), (c) => this.carriers.set(c));
    this.call(this.benefitTypeApi.list(id), (t) => this.benefitTypes.set(t));
  }

  /** The first of Unresolved, Going away (while a decision is pending), Renamed and New that holds plans; else All. */
  private defaultView(): PlanView {
    const ctx = this.context();
    const pending = this.goingAway().some((g) => g.decision === 'PENDING');
    return DEFAULT_ORDER.find((v) => (v !== 'GOING' || pending) && this.plans().some((p) => VIEWS[v].test(p, ctx))) ?? 'ALL';
  }

  recheck() { this.setup.runChecks('P03'); }

  /** A tile click: shows its view; clicking the pressed tile again returns to All. */
  pickView(view: PlanView) {
    this.showView(this.view() === view && view !== 'ALL' ? 'ALL' : view);
  }

  showView(view: PlanView) {
    this.viewChosen = true;
    this.view.set(view);
    this.rule.set(null);
    this.filters.set({});
    this.sort.set(null);
    this.page.set(0);
  }

  search(text: string) {
    this.query.set(text);
    this.page.set(0);
  }

  clearOuterFilters() {
    this.query.set('');
    this.rule.set(null);
    this.page.set(0);
  }

  /** A blocker-panel link: the first view that holds every named plan, filtered to exactly those plans. */
  showRule(checkId: string, planCodes: string[]) {
    const ctx = this.context();
    const plans = planCodes.flatMap((c) => this.planByCode().get(c) ?? []);
    const order: PlanView[] = ['UNRESOLVED', 'GOING', 'RENAMED', 'NEW', 'CONTINUING', 'CHANGED'];
    const view = order.find((v) => plans.length && plans.every((p) => VIEWS[v].test(p, ctx))) ?? 'ALL';
    this.showView(view);
    this.rule.set({ checkId, codes: new Set(planCodes) });
  }

  carriersFor(bplCarrier: string | null | undefined): OfferingCarrier[] {
    return bplCarrier ? this.carriersByBpl().get(bplCarrier) ?? [] : [];
  }

  /** Adds every shown plan of one BPL carrier to the selection. */
  selectBplCarrier(bplCarrier: string) {
    const codes = this.rows().map((r) => r.id).filter((c) => this.planByCode().get(c)?.bplCarrier === bplCarrier);
    this.selected.set(new Set([...this.selected(), ...codes]));
  }

  keepOnlyBplCarrier(bplCarrier: string) {
    this.keepOnly((p) => p.bplCarrier === bplCarrier);
  }

  keepOnlyKind(kind: PlanKind) {
    const ctx = this.context();
    this.keepOnly((p) => kindOf(p, ctx) === kind);
  }

  clearSelection() { this.selected.set(new Set()); }

  /** Up to five example plan codes for a confirmation ("AE-1102, AE-1103 and 10 more"). */
  examplesOf(codes: readonly string[]): string {
    const more = codes.length - examples;
    return codes.slice(0, examples).join(', ') + (more > 0 ? ` and ${more.toLocaleString('en-US')} more` : '');
  }

  carrierName(id: number) { return this.context().carrierNames.get(id) ?? `#${id}`; }

  // ---------- writes

  /** FR-10, AC-15: one carrier for new plans of one BPL carrier; the base plan mapping carrier follows. */
  assign(codes: string[], carrierId: number, then?: () => void) {
    this.bulk(this.planApi.changeManyNew(this.setupId(), codes, { offeringCarrierId: carrierId }),
      `${this.carrierName(carrierId)} assigned`, codes.length > 1 ? `${codes.length} plans · the base plan mapping carrier changed too` : codes[0], then);
  }

  /** FR-13, DD-10: the same base plan for every listed new plan. */
  setBasePlan(codes: string[], change: BaseMappingBulkChange, then?: () => void) {
    this.bulk(this.planApi.changeManyNew(this.setupId(), codes, { baseMapping: change }),
      `Base plan of ${plural(codes.length, 'plan')} updated`, `${change.basePlanCode} from ${this.startLabel()}`, then);
  }

  /** FR-12, BR-07: one decision (and one reason to keep) for several going-away plans. */
  decide(codes: string[], decision: Decision, reason: string | null, then?: () => void) {
    const what = decision === 'CONFIRMED' ? `confirmed; they end on ${this.lastDayLabel()} at activation`
      : decision === 'KEPT' ? 'kept' : 'reset to pending';
    this.bulk(this.planApi.decideMany(this.setupId(), codes, decision, reason?.trim() || null),
      `${plural(codes.length, 'plan')} ${what}`, undefined, then);
  }

  /** FR-12: end continuing plans with one reason; they appear in Going away as Confirmed. */
  endPlans(codes: string[], reason: string, then?: () => void) {
    this.bulk(this.planApi.endPlans(this.setupId(), codes, reason.trim()),
      `${plural(codes.length, 'plan')} will end on ${this.lastDayLabel()}`, 'They are in the Going away view as Confirmed.', then);
  }

  /** Manual entries only; one request per plan. */
  removeGoingAway(codes: string[], then?: () => void) {
    this.bulk(forkJoin(codes.map((code) => this.planApi.removeGoingAway(this.setupId(), code))),
      `${plural(codes.length, 'plan')} removed from going away`, 'They continue in the new plan year.', then);
  }

  /** The drawer of one new plan (FR-11, FR-13, AC-16, AC-18). */
  changePlan(code: string, change: PlanChange, then?: () => void) {
    this.write(this.planApi.changeNew(this.setupId(), code, change), `${code} saved`, undefined, then);
  }

  /** FR-12, DD-6: a corrected new name; the current name again makes the plan continuing. */
  rename(code: string, newName: string, then?: () => void) {
    this.write(this.planApi.rename(this.setupId(), code, newName.trim()), `New name saved for ${code}`, `From ${this.startLabel()}`, then);
  }

  decideOne(code: string, decision: Decision, reason: string | null, then?: () => void) {
    this.write(this.planApi.decide(this.setupId(), code, decision, reason?.trim() || null),
      decision === 'CONFIRMED' ? `${code} ends on ${this.lastDayLabel()}` : decision === 'KEPT' ? `${code} is kept` : `${code} is pending again`, undefined, then);
  }

  /** DD-10: CSV of base plan corrections; per-row results; the list and checks reload when rows were accepted. */
  uploadBasePlans(file: File) {
    this.busy.set(true);
    this.call(this.planApi.importBasePlans(this.setupId(), file), (r) => {
      this.busy.set(false);
      this.baseResult.set(r);
      this.toasts.success('Upload processed', `${r.accepted} accepted · ${r.skipped} skipped · ${r.rejected} rejected`);
      if (r.accepted) this.setup.changed();
    }, () => this.busy.set(false));
  }

  private keepOnly(keep: (p: SetupPlan) => boolean) {
    this.selected.set(new Set([...this.selected()].filter((c) => {
      const p = this.planByCode().get(c);
      return !!p && keep(p);
    })));
  }

  /** A bulk write: the selection clears on success; on a refusal, lock or stale data the list reloads and the selection stays. */
  private bulk<T>(request: Observable<T>, title: string, detail?: string, then?: () => void) {
    this.write(request, title, detail, () => {
      this.clearSelection();
      then?.();
    });
  }

  private write<T>(request: Observable<T>, title: string, detail: string | undefined, then?: () => void) {
    this.busy.set(true);
    this.call(request, () => {
      this.busy.set(false);
      this.toasts.success(title, detail);
      this.setup.changed();
      then?.();
    }, (e: HttpErrorResponse) => {
      this.busy.set(false);
      if ([404, 409, 423].includes(e.status)) this.setup.changed();
    });
  }
}

function countBy<T, K>(items: readonly T[], key: (item: T) => K): Map<K, number> {
  const counts = new Map<K, number>();
  items.forEach((i) => counts.set(key(i), (counts.get(key(i)) ?? 0) + 1));
  return counts;
}
