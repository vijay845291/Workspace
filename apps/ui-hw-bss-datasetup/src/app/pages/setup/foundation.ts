import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { NewAvailability } from '../../core/api/carrier.api';
import { plural } from '../../core/labels';
import { Availability, BenefitType, OfferingCarrier } from '../../core/models';
import { BlockerPanel, CarrierLink } from '../../shared/blocker-panel';
import { Confirmations } from '../../shared/confirm';
import { Modal } from '../../shared/modal';
import { DayPipe } from '../../shared/pipes';
import { SideDrawer } from '../../shared/side-drawer';
import { WorkCell, WorkColumn, WorkRowDetail } from '../../shared/table/work-grid.model';
import { WorkGrid } from '../../shared/table/work-grid';
import { UploadResults } from '../../shared/upload-results';
import { BenefitTypeDialog } from './benefit-type-dialog';
import { CARRIER_COLUMNS, FoundationFacade, TypeChoice } from './foundation.facade';

const EMPTY_AVAILABILITY: NewAvailability = { stateCode: '', postalCode: '', county: '' };
const TYPE_COLUMNS: WorkColumn[] = [
  { key: 'code', label: 'Code', cell: 'code' },
  { key: 'name', label: 'Name' },
  { key: 'source', label: 'Source', cell: 'chip' },
  { key: 'plans', label: 'Plans in setup' },
  { key: 'uses', label: 'Uses' },
  { key: 'action', label: 'Action', cell: 'template', sortable: false, hiddenLabel: true },
];
/** Table names of the carrier-in-use references, as plain nouns. */
const TABLES: Record<string, string> = {
  offering_benefit_plan: 'plan',
  offering_base_benefit_plan_mapping: 'base plan mapping',
  offering_carrier_availability: 'availability row',
  carrier_rule: 'carrier rule',
  bundle_plan: 'bundle plan',
};

type Drawer = { kind: 'add'; bplCarrier: string | null } | { kind: 'rename'; carrier: OfferingCarrier } | { kind: 'availability'; carrierId: number };

/** Phase 02 work screen (design 4.2): blocker panel, carriers by BPL carrier, benefit types. */
@Component({
  selector: 'app-foundation',
  imports: [FormsModule, BlockerPanel, WorkGrid, WorkCell, WorkRowDetail, SideDrawer, Modal, DayPipe, UploadResults, BenefitTypeDialog],
  providers: [FoundationFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (facade.readOnlyReason(); as r) { <div class="notice info">{{ r }}</div> }
    <app-blocker-panel phase="P02" [state]="facade.checks()" [localRules]="['FND']" (recheck)="facade.recheck()" (showCarriers)="showCarriers($event)" />
    @if (facade.nextPhase(); as n) {
      <p class="nextline"><span class="chip blue">Information</span>
        Next: Phase 03 will need {{ plural(n.unresolved, 'plan') }} without a carrier · {{ plural(n.decisions, 'going-away decision') }}. These do not block Phase 02.</p>
    }

    <section class="work" id="carriers" aria-labelledby="carriers-title">
      <div class="work-head">
        <h2 id="carriers-title">Carriers</h2>
        @if (facade.canEdit()) { <button type="button" class="btn" (click)="openAdd(null)">+ Offering carrier</button> }
      </div>
      <app-work-grid caption="BPL carriers and their offering carriers" noun="BPL carrier" [columns]="carrierColumns" [source]="facade.allCarrierRows()" [rows]="facade.carrierRows()"
                     emptyText="No BPL carriers loaded yet." [(filters)]="facade.carrierFilters" [(sort)]="facade.carrierSort" [(page)]="facade.carrierPage" [(expanded)]="facade.expanded">
        <ng-template appCell="without" let-id>
          <span class="muted">{{ bpl(id)?.newPlansWithoutCarrier ?? 0 }}</span>
        </ng-template>
        <ng-template appCell="names" let-id>
          @for (c of facade.carriersByBpl().get(id) ?? []; track c.id; let last = $last) {
            {{ c.name }}@if (c.planCount === 0) { <span class="muted"> (0 plans)</span> }@if (!last) { <span class="muted"> · </span> }
          } @empty { <span class="muted">—</span> }
        </ng-template>
        <ng-template appCell="add" let-id>
          @if (facade.canEdit()) { <button type="button" class="btn sm" (click)="openAdd(id)">Add offering carrier</button> }
        </ng-template>
        <ng-template appRowDetail let-id>
          <div class="oc-list">
            @for (c of facade.carriersByBpl().get(id) ?? []; track c.id) {
              <div class="oc-row">
                <span class="nm">{{ c.name }}</span>
                <span class="muted">{{ plural(c.planCount ?? 0, 'plan') }}</span>
                <span class="muted">{{ earlierNames(c) }}</span>
                <button type="button" class="link" (click)="openAvailability(c)">Availability</button>
                @if (facade.canEdit()) {
                  <button type="button" class="link" (click)="drawer.set({ kind: 'rename', carrier: c })">Rename</button>
                  @if (c.planCount === 0) { <button type="button" class="link danger" [disabled]="facade.busy()" (click)="remove(c)">Remove</button> }
                }
              </div>
            } @empty { <span class="muted">No offering carrier yet.</span> }
          </div>
        </ng-template>
      </app-work-grid>
      <p class="foot-note">“Without a carrier (Phase 03)” is information: assign these plans in Plan mapping; they do not block Phase 02. Only “Not mapped” blocks Phase 02 (FND-02).</p>
    </section>

    <section class="work" id="types" aria-labelledby="types-title">
      <div class="work-head">
        <h2 id="types-title">Benefit types</h2>
        <div class="row">
          <span class="small muted">Show</span>
          <span class="seg">
            <button type="button" [attr.aria-pressed]="!facade.newTypesOnly()" (click)="facade.newTypesOnly.set(false)">All</button>
            <button type="button" [attr.aria-pressed]="facade.newTypesOnly()" (click)="facade.newTypesOnly.set(true)">New in BPL</button>
          </span>
          @if (facade.canEdit()) { <button type="button" class="btn" (click)="typeDialog.set({ type: null })">+ New benefit type</button> }
        </div>
      </div>
      <app-work-grid caption="Benefit types" noun="benefit type" [columns]="typeColumns" [source]="facade.typeRows()" [rows]="facade.typeRows()" [pageSize]="100"
                     emptyText="No benefit types to show.">
        <ng-template appCell="action" let-id>
          @if (facade.canEdit() && typeOf(id)?.newInSetup) { <button type="button" class="btn sm" (click)="typeDialog.set({ type: typeOf(id) })">Map to…</button> }
        </ng-template>
      </app-work-grid>
      <p class="foot-note">A new BPL type is kept as it is unless you map it to a BSS type. The setup’s plans of that type follow the mapping (AC-11).</p>
    </section>

    @switch (drawer()?.kind) {
      @case ('add') {
        <app-side-drawer heading="Add offering carrier" (closed)="closeDrawer()">
          @if (addBpl(); as b) { <dl class="ro-list"><dt>BPL carrier</dt><dd>{{ b }}</dd></dl> }
          @else {
            <label class="field"><span>BPL carrier</span>
              <select class="select" [ngModel]="formBpl()" (ngModelChange)="formBpl.set($event)">
                @for (b of facade.carrierMappings(); track b.bplCarrier) { <option [value]="b.bplCarrier">{{ b.bplCarrier }}</option> }
              </select>
            </label>
          }
          <label class="field"><span>Name</span><input class="input" maxlength="255" placeholder="e.g. Oscar Health Tennessee" [ngModel]="formName()" (ngModelChange)="formName.set($event)">
            <span class="hint" [class.err]="!!nameCheck().error" [class.warn]="!!nameCheck().hint" aria-live="polite">{{ nameCheck().error || nameCheck().hint || 'Must be unique.' }}</span></label>
          <label class="field"><span>Exclusive medical plan (optional)</span><input class="input" maxlength="4" [ngModel]="formExcl()" (ngModelChange)="formExcl.set($event)"></label>
          <div footer>
            <button type="button" class="btn" (click)="closeDrawer()">Cancel</button>
            <button type="button" class="btn primary" [disabled]="facade.busy() || !formName().trim() || !formBpl() || !!nameCheck().error" (click)="saveAdd()">Add carrier</button>
          </div>
        </app-side-drawer>
      }
      @case ('rename') {
        @if (renaming(); as c) {
          <app-side-drawer [heading]="'Rename ' + c.name" (closed)="closeDrawer()">
            <dl class="ro-list">
              <dt>BPL carrier</dt><dd>{{ c.bplCarrier }}</dd>
              <dt>Plans</dt><dd>{{ c.planCount ?? 0 }}</dd>
              <dt>Name history</dt><dd>@for (n of c.nameHistory ?? []; track n.effectiveDate) { <span class="sub">{{ n.name }} · {{ n.effectiveDate | day }} → {{ n.endDate | day }}</span> } @empty { No earlier names }</dd>
            </dl>
            <label class="field"><span>New name</span><input class="input" maxlength="255" [ngModel]="formName()" (ngModelChange)="formName.set($event)">
              <span class="hint" [class.err]="!!nameCheck().error" [class.warn]="!!nameCheck().hint" aria-live="polite">{{ nameCheck().error || nameCheck().hint || 'The new name starts on ' + facade.startLabel() + '; the old name stays in the history (BR-03).' }}</span></label>
            <div footer>
              <button type="button" class="btn" (click)="closeDrawer()">Cancel</button>
              <button type="button" class="btn primary" [disabled]="facade.busy() || !formName().trim() || formName().trim() === c.name || !!nameCheck().error" (click)="saveRename(c)">Save new name</button>
            </div>
          </app-side-drawer>
        }
      }
      @case ('availability') {
        <app-side-drawer [heading]="'Availability of ' + (facade.carrier()?.name ?? '…')" (closed)="closeDrawer()">
          @if (facade.carrier(); as c) {
            <p class="hint" style="margin: 0">Rows in effect on {{ facade.startLabel() }}. Optional: used to suggest a carrier by the plan’s situs state.</p>
            <ul class="stack tight" style="list-style: none; margin: 0; padding: 0">
              @for (a of facade.availability(); track a.id) {
                <li class="row between"><span><strong>{{ a.stateCode }}</strong>{{ a.postalCode ? ' · ' + a.postalCode : '' }} <span class="muted small">{{ a.county || 'All counties' }} · from {{ a.effectiveDate | day }}</span></span>
                  @if (facade.canEdit()) { <button type="button" class="link danger" (click)="removeAvailability(a)">{{ facade.isNew(a) ? 'Delete' : 'End' }}</button> }</li>
              } @empty { <li class="muted">No availability rows.</li> }
            </ul>
            @if (facade.canEdit()) {
              <h3 class="section-title">Add one row</h3>
              <div class="form-grid" style="grid-template-columns: 80px 110px 1fr">
                <label class="field"><span>State</span><input class="input" maxlength="2" [ngModel]="avail().stateCode" (ngModelChange)="patchAvail({ stateCode: $event })"></label>
                <label class="field"><span>ZIP code</span><input class="input" maxlength="5" inputmode="numeric" [ngModel]="avail().postalCode" (ngModelChange)="patchAvail({ postalCode: $event })"></label>
                <label class="field"><span>County (optional)</span><input class="input" [ngModel]="avail().county" (ngModelChange)="patchAvail({ county: $event })"></label>
              </div>
              <button type="button" class="btn sm" style="align-self: flex-start" [disabled]="!availValid()" (click)="addAvailability(c)">Add row</button>
              <h3 class="section-title">Upload ZIP availability</h3>
              <span class="small muted">CSV columns: offering_carrier_id, postal_code, county, state_code. Each row gets a result (FR-35).</span>
              <input type="file" accept=".csv,text/csv" aria-label="ZIP availability CSV" [disabled]="facade.busy()" (change)="upload($event)">
              @if (facade.uploadResult(); as u) { <app-upload-results [result]="u" /> }
            }
          } @else { <span class="muted">Loading…</span> }
          <div footer><button type="button" class="btn" (click)="closeDrawer()">Close</button></div>
        </app-side-drawer>
      }
    }

    @if (typeDialog(); as d) {
      <app-benefit-type-dialog [type]="d.type" [targets]="facade.mapTargets()" [existing]="typeCodes()" [busy]="facade.busy()"
                               (chosen)="applyType(d.type, $event)" (closed)="typeDialog.set(null)" />
    }

    @if (facade.inUse(); as u) {
      <app-modal [heading]="u.carrier.name + ' is in use'" (closed)="facade.inUse.set(null)">
        <p style="margin: 0">The carrier cannot be removed while data refers to it. Rename it instead, or remove these references first:</p>
        <ul style="margin: 0; padding-left: 18px">
          @for (r of references(); track r.table) { <li>{{ r.label }}</li> }
        </ul>
        <div footer><button type="button" class="btn" (click)="facade.inUse.set(null)">Close</button></div>
      </app-modal>
    }
  `,
})
export class Foundation {
  protected readonly facade = inject(FoundationFacade);
  private readonly confirmations = inject(Confirmations);
  protected readonly plural = plural;
  protected readonly carrierColumns = CARRIER_COLUMNS;
  protected readonly typeColumns = TYPE_COLUMNS;

  protected readonly drawer = signal<Drawer | null>(null);
  protected readonly typeDialog = signal<{ type: BenefitType | null } | null>(null);
  protected readonly formName = signal('');
  protected readonly formBpl = signal('');
  protected readonly formExcl = signal('');
  protected readonly avail = signal<NewAvailability>({ ...EMPTY_AVAILABILITY });
  protected readonly closeDrawer = () => this.drawer.set(null);

  protected readonly addBpl = computed(() => { const d = this.drawer(); return d?.kind === 'add' ? d.bplCarrier : null; });
  protected readonly renaming = computed(() => { const d = this.drawer(); return d?.kind === 'rename' ? d.carrier : null; });
  protected readonly nameCheck = computed(() => this.facade.nameCheck(this.formName(), this.renaming()?.id ?? null));
  protected readonly typeCodes = computed(() => this.facade.benefitTypes().map((t) => t.code));
  protected readonly availValid = computed(() => /^[A-Za-z]{2}$/.test(this.avail().stateCode.trim()) && (!this.avail().postalCode.trim() || /^\d{5}$/.test(this.avail().postalCode.trim())));
  protected readonly references = computed(() => Object.entries(this.facade.inUse()?.references ?? {})
    .filter(([, count]) => count > 0).map(([table, count]) => ({ table, label: plural(count, TABLES[table] ?? table) })));
  private readonly bplByName = computed(() => new Map(this.facade.carrierMappings().map((b) => [b.bplCarrier, b])));
  private readonly typeByCode = computed(() => new Map(this.facade.benefitTypes().map((t) => [t.code, t])));

  protected bpl(name: string) { return this.bplByName().get(name); }
  protected typeOf(code: string) { return this.typeByCode().get(code) ?? null; }

  protected earlierNames(c: OfferingCarrier) {
    const earlier = (c.nameHistory ?? []).filter((n) => n.name !== c.name);
    return earlier.length ? `Earlier: ${earlier.map((n) => n.name).join(', ')}` : 'No earlier names';
  }

  protected showCarriers(link: CarrierLink) {
    this.facade.showBplCarriers(link.bplCarriers);
    setTimeout(() => document.getElementById('carriers')?.scrollIntoView({ behavior: 'smooth', block: 'start' }));
  }

  protected openAdd(bplCarrier: string | null) {
    this.formName.set('');
    this.formExcl.set('');
    this.formBpl.set(bplCarrier ?? this.facade.carrierMappings()[0]?.bplCarrier ?? '');
    this.drawer.set({ kind: 'add', bplCarrier });
  }

  protected saveAdd() {
    this.facade.createCarrier(this.formBpl(), this.formName(), this.formExcl(), () => {
      this.facade.expanded.set(new Set([...this.facade.expanded(), this.formBpl()]));
      this.closeDrawer();
    });
  }

  protected saveRename(c: OfferingCarrier) { this.facade.renameCarrier(c, this.formName(), this.closeDrawer); }

  protected openAvailability(c: OfferingCarrier) {
    this.facade.carrier.set(null);
    this.facade.uploadResult.set(null);
    this.avail.set({ ...EMPTY_AVAILABILITY });
    this.facade.selectCarrier(c.id);
    this.drawer.set({ kind: 'availability', carrierId: c.id });
  }

  protected remove(c: OfferingCarrier) {
    this.confirmations.ask({
      heading: `Remove offering carrier “${c.name}”?`,
      message: `${c.name} has no plans in this setup. It is removed only if no plans, base mappings, availability, carrier rules or bundle plans refer to it. The removal is audited.`,
      action: 'Remove',
      tone: 'danger',
    }, () => this.facade.removeCarrier(c));
  }

  protected applyType(type: BenefitType | null, choice: TypeChoice) { this.facade.applyType(type, choice, () => this.typeDialog.set(null)); }

  protected patchAvail(patch: Partial<NewAvailability>) { this.avail.update((a) => ({ ...a, ...patch })); }

  protected addAvailability(c: OfferingCarrier) {
    this.facade.addAvailability(c.id, this.avail(), () => this.avail.set({ ...EMPTY_AVAILABILITY }));
  }

  protected removeAvailability(a: Availability) {
    const place = `${a.stateCode}${a.postalCode ? ' ' + a.postalCode : ''}`;
    this.confirmations.ask(this.facade.isNew(a)
      ? { heading: 'Delete availability', message: `The ${place} row was added in this setup and is deleted.`, action: 'Delete', tone: 'danger' }
      : { heading: 'End availability', message: `The ${place} row ends the day before the new plan year starts.`, action: 'End row', tone: 'danger' },
    () => this.facade.removeAvailability(a));
  }

  protected upload(event: Event) {
    const field = event.target as HTMLInputElement;
    const file = field.files?.[0];
    field.value = '';
    if (file) this.facade.uploadAvailability(file);
  }
}
