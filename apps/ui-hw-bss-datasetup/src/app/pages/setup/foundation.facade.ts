import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { forkJoin, switchMap } from 'rxjs';
import { BenefitTypeApi } from '../../core/api/benefit-type.api';
import { CarrierApi, NewAvailability } from '../../core/api/carrier.api';
import { calls } from '../../core/calls';
import { lastRun } from '../../core/checks';
import { describe } from '../../core/interceptors';
import { formatDate, plural } from '../../core/labels';
import { Availability, BenefitType, CarrierMapping, NewBenefitType, OfferingCarrier, Problem, UploadResult } from '../../core/models';
import { Toasts } from '../../core/toast';
import { Filters, Sort } from '../../shared/table/table.model';
import { WorkColumn, WorkRow, visibleRows } from '../../shared/table/work-grid.model';
import { SetupFacade } from './setup.facade';

/** The result of the live name check of an offering carrier (FND-04 and the similar-name hint). */
export interface NameCheck { error: string; hint: string; }
/** A refused removal: the carrier and the rows per table that still refer to it. */
export interface CarrierInUse { carrier: OfferingCarrier; references: Record<string, number>; }
/** "Map to…" (FR-07, DD-2): keep the new type, map it to a BSS type, or create a BSS type and map to it. */
export type TypeChoice = { kind: 'keep' } | { kind: 'map'; target: string } | { kind: 'create'; type: NewBenefitType };

const norm = (s: string) => s.toLowerCase().replace(/\s+/g, '');

export const CARRIER_COLUMNS: WorkColumn[] = [
  { key: 'bpl', label: 'BPL carrier', filter: 'text' },
  { key: 'status', label: 'Status', cell: 'chip', filter: 'values' },
  { key: 'newPlans', label: 'New plans' },
  { key: 'without', label: 'Without a carrier (Phase 03)', cell: 'template' },
  { key: 'names', label: 'Offering carriers', cell: 'template', filter: 'text', wrap: true },
  { key: 'add', label: 'Actions', cell: 'template', sortable: false, hiddenLabel: true },
];

/**
 * Phase 02 foundation: the Phase 02 checks, BPL carriers with their offering carriers (FR-08, BR-09, DD-3, DD-9)
 * and benefit types with mapping and create (FR-07, BR-08, DD-2).
 */
@Injectable()
export class FoundationFacade {
  private readonly benefitTypeApi = inject(BenefitTypeApi);
  private readonly carrierApi = inject(CarrierApi);
  private readonly setup = inject(SetupFacade);
  private readonly toasts = inject(Toasts);
  private readonly call = calls();

  readonly benefitTypes = signal<BenefitType[]>([]);
  readonly carrierMappings = signal<CarrierMapping[]>([]);
  readonly carriers = signal<OfferingCarrier[]>([]);
  readonly carrier = signal<OfferingCarrier | null>(null);
  /** ZIP and county rows of the open carrier on the plan-year start date. */
  readonly availability = signal<Availability[]>([]);
  readonly uploadResult = signal<UploadResult | null>(null);
  readonly inUse = signal<CarrierInUse | null>(null);
  readonly busy = signal(false);
  readonly newTypesOnly = signal(false);

  readonly carrierFilters = signal<Filters>({});
  readonly carrierSort = signal<Sort | null>(null);
  readonly carrierPage = signal(0);
  readonly expanded = signal<ReadonlySet<string>>(new Set());

  readonly checks = computed(() => this.setup.checks().P02);
  readonly canEdit = computed(() => this.setup.editable('P02'));
  readonly readOnlyReason = computed(() => this.setup.readOnlyReason('P02'));
  readonly planYearStart = computed(() => this.setup.setup()?.planYearStart ?? '');
  readonly startLabel = computed(() => formatDate(this.planYearStart()));
  /** BR-08, FND-03: a new BPL type can use a BSS type that is not itself mapped and is not new from BPL. */
  readonly mapTargets = computed(() => this.benefitTypes().filter((t) => !t.mappedBenefitTypeCode && !t.newInSetup));
  readonly shownTypes = computed(() => this.benefitTypes().filter((t) => !this.newTypesOnly() || t.newInSetup));
  readonly typeRows = computed<WorkRow[]>(() => this.shownTypes().map((t) => ({
    id: t.code,
    cells: {
      code: t.code,
      name: t.name,
      source: t.newInSetup ? 'New from BPL' : 'In BSS',
      plans: String(t.setupPlans ?? 0),
      uses: t.newInSetup ? (t.mappedBenefitTypeCode ? `${t.mappedBenefitTypeCode} (mapped)` : `${t.code} (kept as new)`) : '',
    },
    tones: { source: t.newInSetup ? 'blue' : 'grey' },
  })));

  readonly carriersByBpl = computed(() => {
    const byBpl = new Map<string, OfferingCarrier[]>();
    this.carriers().forEach((c) => byBpl.set(c.bplCarrier, [...(byBpl.get(c.bplCarrier) ?? []), c]));
    return byBpl;
  });
  /** Every BPL carrier row, before the header filters. */
  readonly allCarrierRows = computed<WorkRow[]>(() => this.carrierMappings().map((b) => ({
    id: b.bplCarrier,
    cells: {
      bpl: b.bplCarrier,
      status: b.mappedOfferingCarriers.length ? 'Mapped' : 'Not mapped',
      newPlans: String(b.newPlanCount),
      without: String(b.newPlansWithoutCarrier),
      names: b.mappedOfferingCarriers.map((c) => c.name).join(' · '),
    },
    // FND-02 blocks only a BPL carrier that new plans use.
    tones: { status: b.mappedOfferingCarriers.length ? 'green' : b.newPlanCount ? 'red' : 'grey' },
  })));
  readonly carrierRows = computed(() => visibleRows(this.allCarrierRows(), this.carrierFilters(), this.carrierSort()));

  /** DD-3: Phase 03 work shown during Phase 02 as information, from the Phase 03 checks. */
  readonly nextPhase = computed(() => {
    if (this.setup.setup()?.currentPhase !== 'P02') return null;
    const run = lastRun(this.setup.checks().P03);
    if (!run) return null;
    const rows = (id: string) => run.report.checks.find((c) => c.checkId === id)?.rowCount ?? 0;
    return { unresolved: rows('PLN-01'), decisions: rows('PLN-05') };
  });

  constructor() {
    effect(() => {
      this.setup.version();
      const id = this.setup.id();
      if (id) untracked(() => this.load(id));
    });
    effect(() => {
      const id = this.setup.id();
      if (!id) return;
      untracked(() => {
        this.setup.runChecks('P02');
        this.setup.runChecks('P03');
      });
    });
  }

  private load(id: number) {
    this.call(this.benefitTypeApi.list(id), (t) => this.benefitTypes.set(t));
    this.call(this.carrierApi.mapping(id), (b) => this.carrierMappings.set(b));
    this.call(this.carrierApi.list({ setupId: id }), (c) => this.carriers.set(c));
    const selected = this.carrier();
    if (selected) this.selectCarrier(selected.id);
  }

  recheck() { this.setup.runChecks('P02'); }

  /** A blocker-panel link: the carriers table filtered to the named BPL carriers, expanded. */
  showBplCarriers(bplCarriers: string[]) {
    this.carrierFilters.set(bplCarriers.length === 1 ? { bpl: { kind: 'text', text: bplCarriers[0] } } : {});
    this.carrierPage.set(0);
    this.expanded.set(new Set(bplCarriers));
  }

  carrierById(id: number) { return this.carriers().find((c) => c.id === id) ?? null; }

  /** FND-04: a name equal to another, ignoring case and spaces, is an error; one that contains another (or is contained) gets a hint. */
  nameCheck(name: string, selfId: number | null): NameCheck {
    const n = norm(name);
    if (!n) return { error: '', hint: '' };
    const others = this.carriers().filter((c) => c.id !== selfId);
    const same = others.find((c) => norm(c.name) === n);
    if (same) return { error: `“${same.name}” already exists (names are unique, ignoring case and spaces; FND-04).`, hint: '' };
    const close = others.find((c) => norm(c.name).includes(n) || n.includes(norm(c.name)));
    return { error: '', hint: close ? `Close to “${close.name}” (${close.bplCarrier}). Check that this is a different carrier.` : '' };
  }

  /** FR-08, BR-09: after the create, the toast says how many plans without a carrier got a suggestion. */
  createCarrier(bplCarrier: string, name: string, exclMedPlan: string, then: () => void) {
    const before = this.carrierMappings().find((b) => b.bplCarrier === bplCarrier)?.newPlansWithoutCarrier ?? 0;
    this.busy.set(true);
    this.call(this.carrierApi.create(this.setup.id(), { name: name.trim(), bplCarrier, exclMedPlan: exclMedPlan.trim() || null }).pipe(
      switchMap(() => this.carrierApi.mapping(this.setup.id())),
    ), (after) => {
      this.busy.set(false);
      const left = after.find((b) => b.bplCarrier === bplCarrier)?.newPlansWithoutCarrier ?? 0;
      const suggested = Math.max(0, before - left);
      this.toasts.success(`${name.trim()} created`, before
        ? `${plural(suggested, 'plan')} without a carrier got a suggestion${left ? `; ${plural(left, 'plan')} still need one in Plan mapping` : ''}.`
        : 'No plan was waiting for this BPL carrier.');
      this.setup.changed();
      then();
    }, () => this.done());
  }

  /** BR-03: the new name starts on the plan-year start date; the old name stays in the history. */
  renameCarrier(carrier: OfferingCarrier, name: string, then: () => void) {
    this.busy.set(true);
    this.call(this.carrierApi.change(this.setup.id(), carrier.id, { name: name.trim() }), () => {
      this.busy.set(false);
      this.toasts.success('Carrier renamed', `${name.trim()} from ${this.startLabel()}`);
      this.setup.changed();
      then();
    }, () => this.done());
  }

  /** DD-9: only a carrier nothing refers to; a 409 carrier-in-use shows the references per table. */
  removeCarrier(carrier: OfferingCarrier) {
    this.busy.set(true);
    this.call(this.carrierApi.remove(this.setup.id(), carrier.id), () => {
      this.busy.set(false);
      this.toasts.success(`${carrier.name} removed`, 'The removal is audited.');
      this.setup.changed();
    }, (e: HttpErrorResponse) => {
      this.busy.set(false);
      const problem = (e.error ?? {}) as Problem;
      if (e.status === 409 && problem.references) this.inUse.set({ carrier, references: problem.references });
      else this.toasts.error(problem.title ?? `Request failed (${e.status || 'network'})`, describe(problem, e));
      this.setup.changed();
    });
  }

  /** FR-07, BR-08, DD-2: the setup's plans of the type follow the mapping (AC-11). */
  applyType(type: BenefitType | null, choice: TypeChoice, then: () => void) {
    const id = this.setup.id();
    this.busy.set(true);
    if (choice.kind === 'create') {
      const create = this.benefitTypeApi.create(id, choice.type);
      const request = type ? create.pipe(switchMap((t) => this.benefitTypeApi.map(id, type.code, t.code))) : create;
      this.call(request, () => this.typeDone(type ? `${choice.type.code} created; ${type.code} now uses it` : `${choice.type.code} created`, type, then),
        () => this.done());
      return;
    }
    if (!type) return this.done();
    const target = choice.kind === 'map' ? choice.target : null;
    this.call(this.benefitTypeApi.map(id, type.code, target),
      () => this.typeDone(target ? `${type.code} now uses ${target}` : `${type.code} kept as a new type`, type, then), () => this.done());
  }

  /** The carrier with its name history and the availability in effect on the setup's plan-year start date. */
  selectCarrier(id: number) {
    const setupId = this.setup.id();
    this.call(forkJoin({ carrier: this.carrierApi.get(id, setupId), rows: this.carrierApi.availability(id, setupId) }), ({ carrier, rows }) => {
      this.carrier.set(carrier);
      this.availability.set(rows);
    });
  }

  /** Rows starting on or after the new plan year are deleted; older rows are ended the day before it. */
  isNew(a: Availability) { return a.effectiveDate >= this.planYearStart(); }

  addAvailability(carrierId: number, body: NewAvailability, then: () => void) {
    this.call(this.carrierApi.addAvailability(this.setup.id(), carrierId, { ...body, stateCode: body.stateCode.toUpperCase() }), () => {
      this.toasts.success('Availability added', `From ${this.startLabel()}`);
      this.setup.changed();
      then();
    });
  }

  removeAvailability(a: Availability) {
    const wasNew = this.isNew(a);
    this.call(this.carrierApi.removeAvailability(this.setup.id(), a.offeringCarrierId, a.id), () => {
      this.toasts.success(wasNew ? 'Availability deleted' : 'Availability ends the day before the new plan year starts');
      this.setup.changed();
    });
  }

  uploadAvailability(file: File) {
    this.busy.set(true);
    this.call(this.carrierApi.importAvailability(this.setup.id(), file), (r) => {
      this.busy.set(false);
      this.uploadResult.set(r);
      this.toasts.success('Upload processed', `${r.accepted} accepted · ${r.skipped} skipped · ${r.rejected} rejected`);
      this.setup.changed();
    }, () => this.done());
  }

  private typeDone(title: string, type: BenefitType | null, then: () => void) {
    this.busy.set(false);
    this.toasts.success(title, type ? `${plural(type.setupPlans ?? 0, 'plan')} of this setup follow the mapping (AC-11).` : undefined);
    this.setup.changed();
    then();
  }

  private done() {
    this.busy.set(false);
    this.setup.changed();
  }
}
