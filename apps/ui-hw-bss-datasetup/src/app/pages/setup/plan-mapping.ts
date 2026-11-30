import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { plural } from '../../core/labels';
import { PlanChange } from '../../core/models';
import { BlockerPanel, PlanLink } from '../../shared/blocker-panel';
import { Modal } from '../../shared/modal';
import { SideDrawer } from '../../shared/side-drawer';
import { SummaryTiles } from '../../shared/summary-tiles';
import { WorkCell } from '../../shared/table/work-grid.model';
import { RowOpened, WorkGrid } from '../../shared/table/work-grid';
import { BaseUpload } from './base-upload';
import { BulkBar } from './bulk-bar';
import { DecisionChoice, PlanDrawer } from './plan-drawer';
import { PAGE_SIZES, PlanMappingFacade } from './plan-mapping.facade';
import { isPlanView, isUnresolved } from './plan-rows';

/** Rule-ID prefixes whose records are fixed on this tab; FND rules link to the Benefit types and carriers tab. */
const PLAN_RULES = ['BPL', 'PLN', 'NAM', 'REG', 'BAS'] as const;

/** A confirmation of a bulk action, with the plans it changes. */
type BulkDialog =
  | { kind: 'assign'; codes: string[]; carrierId: number }
  | { kind: 'confirm'; codes: string[] }
  | { kind: 'keep'; codes: string[] }
  | { kind: 'end'; codes: string[] }
  | { kind: 'base'; codes: string[] }
  | { kind: 'remove'; codes: string[] };

/** The open drawer: one plan, or the base plan CSV upload. */
type Drawer = { kind: 'plan'; code: string } | { kind: 'upload' };

/**
 * Phase 03 work screen (design 4.3): blocker panel, summary tiles that set the view, one work table with
 * header filters and selection across pages, the bulk bar, the plan drawer and the base plan CSV upload.
 */
@Component({
  selector: 'app-plan-mapping',
  imports: [FormsModule, BlockerPanel, SummaryTiles, WorkGrid, WorkCell, BulkBar, PlanDrawer, SideDrawer, BaseUpload, Modal],
  providers: [PlanMappingFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (facade.readOnlyReason(); as r) { <div class="notice info">{{ r }}</div> }
    <app-blocker-panel phase="P03" [state]="facade.checks()" [localRules]="planRules" otherTab="Benefit types and carriers"
                       (recheck)="recheck()" (showPlans)="showRule($event)" (openRule)="openFoundation()" />

    <app-summary-tiles label="Plan classes; each tile filters the table" [tiles]="facade.tiles()" [chosen]="facade.view()" (picked)="pickView($event)" />

    <section class="work" aria-label="Plans in this setup">
      <div class="toolbar">
        <input class="ctl search" type="search" placeholder="Search plan ID or name" aria-label="Search plan ID or name"
               [ngModel]="facade.query()" (ngModelChange)="facade.search($event)">
        <span class="small muted">{{ facade.viewLabel() }} · {{ count(facade.rows().length) }}</span>
        @if (facade.view() !== 'ALL') {
          <button type="button" class="link small" (click)="facade.showView('ALL')">Show all {{ count(facade.plans().length) }}</button>
        }
        <div class="tool-right">
          @if (facade.view() === 'BASE' && facade.canEdit()) {
            <button type="button" class="btn sm" (click)="drawer.set({ kind: 'upload' })">Bulk update base plans…</button>
          }
          @if (facade.canEdit() && facade.bplOptions().length) {
            <label class="small muted" for="select-bpl">Select all of BPL carrier</label>
            <select id="select-bpl" class="ctl" (change)="selectBpl($event)">
              <option value="">Choose…</option>
              @for (b of facade.bplOptions(); track b.name) { <option [value]="b.name">{{ b.name }} ({{ b.count }})</option> }
            </select>
          }
          <label class="small muted" for="page-size">Rows</label>
          <select id="page-size" class="ctl" [ngModel]="facade.pageSize()" (ngModelChange)="setPageSize($event)">
            @for (n of pageSizes; track n) { <option [ngValue]="n">{{ n }}</option> }
          </select>
        </div>
      </div>

      @if (facade.canEdit() && selectionBar(); as s) {
        <app-bulk-bar [selection]="s" [hidden]="facade.hiddenSelected()" [baseView]="facade.view() === 'BASE'" [lastDay]="facade.lastDayLabel()" [busy]="facade.busy()"
                      (assign)="dialog.set({ kind: 'assign', codes: s.codes, carrierId: $event })"
                      (setBase)="openBaseDialog(s.codes)"
                      (keepBplCarrier)="facade.keepOnlyBplCarrier($event)" (keepKind)="facade.keepOnlyKind($event)"
                      (confirmEnd)="dialog.set({ kind: 'confirm', codes: s.codes })"
                      (keep)="openReasonDialog('keep', s.codes)" (end)="openReasonDialog('end', s.codes)"
                      (reset)="facade.decide(s.codes, 'PENDING', null)"
                      (remove)="dialog.set({ kind: 'remove', codes: s.codes })" (clear)="facade.clearSelection()" />
      }

      <app-work-grid [caption]="facade.viewLabel()" noun="plan" [columns]="facade.columns()" [source]="facade.source()" [rows]="facade.rows()"
                     [emptyText]="emptyText()" [pageSize]="facade.pageSize()" [selectable]="facade.canEdit()" [openable]="true" openLabel="Open"
                     [chips]="facade.chips()" [outerFiltered]="facade.outerFiltered()"
                     [(filters)]="facade.filters" [(sort)]="facade.sort" [(page)]="facade.page" [(selected)]="facade.selected"
                     (opened)="open($event)" (chipRemoved)="facade.rule.set(null)" (clearedAll)="facade.clearOuterFilters()">
        <ng-template appCell="carrier" let-id>
          @let p = facade.planByCode().get(id);
          @if (p) {
            @if (p.classification === 'NEW' && facade.canEdit()) {
              <div class="cell-oc">
                @if (unresolved(p)) { <span class="chip red">Unresolved</span> }
                <select [attr.aria-label]="'Offering carrier for ' + p.code" [value]="p.offeringCarrierId ?? ''" [disabled]="facade.busy()" (change)="assignOne(p.code, $event)">
                  @if (!p.offeringCarrierId) { <option value="">Assign…</option> }
                  @for (c of facade.carriersFor(p.bplCarrier); track c.id) { <option [value]="c.id">{{ c.name }}</option> }
                </select>
              </div>
            } @else if (p.offeringCarrierId) {
              <span class="long">{{ facade.carrierName(p.offeringCarrierId) }}</span>
            } @else { <span class="chip red">Unresolved</span> }
          }
        </ng-template>
        <ng-template appCell="ends" let-id>
          @let g = facade.context().going.get(id);
          @if (g?.decision === 'CONFIRMED') { <strong>{{ facade.lastDayLabel() }}</strong> } @else { <span class="muted">—</span> }
        </ng-template>
      </app-work-grid>
    </section>

    @switch (drawer()?.kind) {
      @case ('plan') {
        @if (drawerPlan(); as p) {
          <app-plan-drawer [plan]="p" [entry]="facade.context().going.get(p.code) ?? null" [carriers]="facade.carriersFor(p.bplCarrier)"
                           [carrierName]="p.offeringCarrierId ? facade.carrierName(p.offeringCarrierId) : ''"
                           [typeName]="facade.context().typeNames.get(p.benefitTypeCode) ?? p.benefitTypeCode"
                           [associable]="associable()" [canEdit]="facade.canEdit()" [busy]="facade.busy()"
                           [start]="facade.startLabel()" [lastDay]="facade.lastDayLabel()"
                           (save)="savePlan(p.code, $event)" (decide)="decideOne(p.code, $event)" (rename)="facade.rename(p.code, $event, closeDrawer)"
                           (end)="facade.endPlans([p.code], $event, closeDrawer)" (removeGoing)="dialog.set({ kind: 'remove', codes: [p.code] })"
                           (closed)="closeDrawer()" />
        }
      }
      @case ('upload') {
        <app-side-drawer heading="Bulk update base plans" (closed)="closeDrawer()">
          <app-base-upload [setupId]="facade.setupId()" [start]="facade.startLabel()" [result]="facade.baseResult()" [busy]="facade.busy()"
                           (file)="facade.uploadBasePlans($event)" />
          <div footer><button type="button" class="btn" (click)="closeDrawer()">Close</button></div>
        </app-side-drawer>
      }
    }

    @if (dialog(); as d) {
      <app-modal [heading]="dialogHeading()" (closed)="dialog.set(null)">
        <div class="examples">{{ facade.examplesOf(d.codes) }}</div>
        @switch (d.kind) {
          @case ('assign') { <p style="margin: 0">One request: all {{ d.codes.length }} plans change or none. The base plan mapping carrier changes too (AC-15).</p> }
          @case ('confirm') { <p style="margin: 0">{{ count(d.codes.length) }} end on <strong>{{ facade.lastDayLabel() }}</strong>, the last day of the current plan year, at activation.</p> }
          @case ('keep') { <p style="margin: 0">The plans continue in the new plan year. One reason is recorded for every selected plan (BR-07, AC-17).</p> }
          @case ('end') { <p style="margin: 0">The plans end on <strong>{{ facade.lastDayLabel() }}</strong> at activation and appear in the Going away view as Confirmed.</p> }
          @case ('remove') { <p style="margin: 0">The plans were ended manually in this setup. Removing them keeps them active in the new plan year.</p> }
          @case ('base') {
            <p style="margin: 0">One base plan code and description for every selected plan, from {{ facade.startLabel() }} (FR-13).</p>
            <label class="field"><span>Base plan code</span><input class="input mono" maxlength="32" [ngModel]="baseCode()" (ngModelChange)="baseCode.set($event)"></label>
            <label class="field"><span>Base plan description</span><input class="input" maxlength="255" [ngModel]="baseDesc()" (ngModelChange)="baseDesc.set($event)"></label>
          }
        }
        @if (d.kind === 'keep' || d.kind === 'end') {
          <label class="field"><span>Reason (required, one for all)</span><textarea class="textarea" maxlength="1000" [ngModel]="reason()" (ngModelChange)="reason.set($event)"></textarea></label>
        }
        <div footer>
          <button type="button" class="btn" (click)="dialog.set(null)">Cancel</button>
          <button type="button" class="btn" [class.primary]="d.kind !== 'end' && d.kind !== 'remove'" [class.danger]="d.kind === 'end' || d.kind === 'remove'"
                  [disabled]="facade.busy() || !dialogReady()" (click)="accept(d)">{{ dialogAction() }}</button>
        </div>
      </app-modal>
    }
  `,
})
export class PlanMapping {
  protected readonly facade = inject(PlanMappingFacade);
  private readonly router = inject(Router);
  protected readonly planRules = PLAN_RULES;
  protected readonly pageSizes = PAGE_SIZES;
  protected readonly count = (n: number) => plural(n, 'plan');
  protected readonly unresolved = isUnresolved;

  protected readonly drawer = signal<Drawer | null>(null);
  protected readonly dialog = signal<BulkDialog | null>(null);
  protected readonly reason = signal('');
  protected readonly baseCode = signal('');
  protected readonly baseDesc = signal('');
  protected readonly closeDrawer = () => this.drawer.set(null);

  protected readonly selectionBar = computed(() => {
    const s = this.facade.selection();
    return s.kind === 'none' ? null : s;
  });
  protected readonly drawerPlan = computed(() => {
    const d = this.drawer();
    return d?.kind === 'plan' ? this.facade.planByCode().get(d.code) ?? null : null;
  });
  /** Associated-plan suggestions: plans that are not going away (PLN-04). */
  protected readonly associable = computed(() => {
    const going = this.facade.context().going;
    return this.facade.plans().filter((p) => !going.has(p.code));
  });
  protected readonly emptyText = computed(() => (this.facade.view() === 'UNRESOLVED' ? 'Every new plan has an offering carrier.' : this.facade.loaded() ? 'No plans in this view.' : 'Loading plans…'));

  protected readonly dialogHeading = computed(() => {
    const d = this.dialog();
    if (!d) return '';
    const n = d.codes.length;
    switch (d.kind) {
      case 'assign': return `Assign ${this.facade.carrierName(d.carrierId)} to ${plural(n, 'plan')}?`;
      case 'confirm': return `Confirm ${plural(n, 'going-away plan')}?`;
      case 'keep': return `Keep ${plural(n, 'plan')}?`;
      case 'end': return `End ${plural(n, 'plan')}?`;
      case 'base': return `Set the base plan of ${plural(n, 'plan')}`;
      case 'remove': return `Remove ${plural(n, 'plan')} from going away?`;
    }
  });
  protected readonly dialogAction = computed(() => {
    const d = this.dialog();
    if (!d) return '';
    const n = d.codes.length;
    return { assign: `Assign to ${n}`, confirm: `Confirm ${n}`, keep: `Keep ${n}`, end: `End ${n}`, base: `Update ${n}`, remove: 'Remove' }[d.kind];
  });
  protected readonly dialogReady = computed(() => {
    const d = this.dialog();
    if (d?.kind === 'keep' || d?.kind === 'end') return !!this.reason().trim();
    if (d?.kind === 'base') return !!this.baseCode().trim() && !!this.baseDesc().trim();
    return true;
  });

  protected pickView(view: string) { if (isPlanView(view)) this.facade.pickView(view); }

  protected recheck() { this.facade.recheck(); }

  protected showRule(link: PlanLink) {
    this.facade.showRule(link.checkId, link.planCodes);
    setTimeout(() => document.querySelector('app-work-grid')?.scrollIntoView({ behavior: 'smooth', block: 'start' }));
  }

  protected openFoundation() { this.router.navigate(['/setups', this.facade.setupId(), 'benefit-types-carriers']); }

  protected setPageSize(size: number) {
    this.facade.pageSize.set(size);
    this.facade.page.set(0);
  }

  protected selectBpl(event: Event) {
    const select = event.target as HTMLSelectElement;
    if (select.value) this.facade.selectBplCarrier(select.value);
    select.value = '';
  }

  protected assignOne(code: string, event: Event) {
    const id = Number((event.target as HTMLSelectElement).value);
    if (id) this.facade.assign([code], id);
  }

  protected open(row: RowOpened) { this.drawer.set({ kind: 'plan', code: row.id }); }

  protected savePlan(code: string, change: PlanChange) { this.facade.changePlan(code, change, this.closeDrawer); }

  protected decideOne(code: string, choice: DecisionChoice) { this.facade.decideOne(code, choice.decision, choice.reason, this.closeDrawer); }

  protected openReasonDialog(kind: 'keep' | 'end', codes: string[]) {
    this.reason.set('');
    this.dialog.set({ kind, codes });
  }

  protected openBaseDialog(codes: string[]) {
    this.baseCode.set('');
    this.baseDesc.set('');
    this.dialog.set({ kind: 'base', codes });
  }

  protected accept(d: BulkDialog) {
    const done = () => {
      this.dialog.set(null);
      if (d.kind === 'remove') this.closeDrawer();
    };
    switch (d.kind) {
      case 'assign': return this.facade.assign(d.codes, d.carrierId, done);
      case 'confirm': return this.facade.decide(d.codes, 'CONFIRMED', null, done);
      case 'keep': return this.facade.decide(d.codes, 'KEPT', this.reason(), done);
      case 'end': return this.facade.endPlans(d.codes, this.reason(), done);
      case 'base': return this.facade.setBasePlan(d.codes, { basePlanCode: this.baseCode().trim(), basePlanDescription: this.baseDesc().trim() }, done);
      case 'remove': return this.facade.removeGoingAway(d.codes, done);
    }
  }
}
