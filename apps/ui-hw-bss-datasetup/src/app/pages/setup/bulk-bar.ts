import { ChangeDetectionStrategy, Component, computed, input, linkedSignal, output } from '@angular/core';
import { BulkSelection } from './plan-mapping.facade';
import { PlanKind } from './plan-rows';

/** "1 new plan" or "All 12 are new plans". */
const allAre = (n: number, noun: string) => (n === 1 ? `1 ${noun}` : `All ${n} are ${noun}s`);

/** Actions that fit the selected plans (design 4.3, bulk bar); each is one all-or-nothing request after a confirmation. */
@Component({
  selector: 'app-bulk-bar',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="bulk" role="region" aria-label="Bulk actions">
      <span class="sum">{{ summary() }}</span>
      @if (hidden()) { <span class="small muted">{{ count() }} selected ({{ hidden() }} not in this view)</span> }
      @switch (selection().kind) {
        @case ('new') {
          @if (oneBpl()) {
            <label class="small muted" for="bulk-carrier">Assign offering carrier</label>
            <select id="bulk-carrier" class="ctl" [value]="carrierId() ?? ''" (change)="chooseCarrier($event)">
              @for (c of carriers(); track c.id) { <option [value]="c.id">{{ c.name }}</option> }
            </select>
            <button type="button" class="btn primary sm" [disabled]="!carrierId() || busy()" (click)="assignChosen()">Assign to {{ count() }}</button>
          } @else {
            <button type="button" class="btn sm" disabled aria-describedby="bulk-why">Assign offering carrier</button>
            @for (b of bplCarriers(); track b.name) {
              <button type="button" class="btn sm" (click)="keepBplCarrier.emit(b.name)">Keep only {{ b.name }} ({{ b.count }})</button>
            }
          }
          @if (baseView()) { <button type="button" class="btn sm" [disabled]="busy()" (click)="setBase.emit()">Set base plan ({{ count() }})…</button> }
        }
        @case ('going') {
          <button type="button" class="btn primary sm" [disabled]="busy()" (click)="confirmEnd.emit()">Confirm ({{ count() }})</button>
          <button type="button" class="btn sm" [disabled]="busy()" (click)="keep.emit()">Keep ({{ count() }})…</button>
          <button type="button" class="btn sm" [disabled]="busy()" (click)="reset.emit()">Reset to pending</button>
          @if (allManual()) { <button type="button" class="btn danger sm" [disabled]="busy()" (click)="remove.emit()">Remove from going away ({{ count() }})</button> }
        }
        @case ('continuing') {
          <button type="button" class="btn danger sm" [disabled]="busy()" (click)="end.emit()">End plans ({{ count() }})…</button>
        }
        @case ('mixed') {
          @for (k of kinds(); track k.kind) {
            <button type="button" class="btn sm" (click)="keepKind.emit(k.kind)">Keep only {{ k.name }} ({{ k.count }})</button>
          }
        }
      }
      <button type="button" class="link grow" (click)="clear.emit()">Clear selection</button>
      @if (reason(); as r) { <span class="reason" id="bulk-why">{{ r }}</span> }
    </div>
  `,
})
export class BulkBar {
  readonly selection = input.required<Exclude<BulkSelection, { kind: 'none' }>>();
  readonly hidden = input(0);
  /** The Base mappings view offers "Set base plan" for new plans (DD-10). */
  readonly baseView = input(false);
  readonly lastDay = input.required<string>();
  readonly busy = input(false);
  readonly assign = output<number>();
  readonly setBase = output<void>();
  readonly keepBplCarrier = output<string>();
  readonly keepKind = output<PlanKind>();
  readonly confirmEnd = output<void>();
  readonly keep = output<void>();
  readonly reset = output<void>();
  readonly remove = output<void>();
  readonly end = output<void>();
  readonly clear = output<void>();

  protected readonly count = computed(() => this.selection().codes.length);
  protected readonly carriers = computed(() => { const s = this.selection(); return s.kind === 'new' ? s.carriers : []; });
  protected readonly bplCarriers = computed(() => { const s = this.selection(); return s.kind === 'new' ? s.bplCarriers : []; });
  protected readonly kinds = computed(() => { const s = this.selection(); return s.kind === 'mixed' ? s.kinds : []; });
  protected readonly allManual = computed(() => { const s = this.selection(); return s.kind === 'going' && s.allManual; });
  protected readonly oneBpl = computed(() => this.bplCarriers().length === 1);
  /** The chosen carrier; starts on the first offering carrier of the BPL carrier whenever the choice changes. */
  protected readonly carrierId = linkedSignal<number | null>(() => this.carriers()[0]?.id ?? null);

  protected chooseCarrier(event: Event) {
    this.carrierId.set(Number((event.target as HTMLSelectElement).value) || null);
  }

  protected assignChosen() {
    const id = this.carrierId();
    if (id) this.assign.emit(id);
  }

  protected readonly summary = computed(() => {
    const s = this.selection();
    const n = this.count();
    switch (s.kind) {
      case 'new': return this.oneBpl() ? `${allAre(n, 'new plan')} of ${s.bplCarriers[0].name}` : `${n} new plans of ${s.bplCarriers.length} BPL carriers`;
      case 'going': return allAre(n, 'going-away plan');
      case 'continuing': return allAre(n, 'continuing or renamed plan');
      case 'mixed': return `${n} selected: ${s.kinds.map((k) => `${k.count} ${k.name}`).join(', ')}`;
    }
  });

  protected readonly reason = computed(() => {
    const s = this.selection();
    switch (s.kind) {
      case 'new':
        if (this.oneBpl()) return this.carriers().length ? '' : `${s.bplCarriers[0].name} has no offering carrier yet; add one on the Benefit types and carriers tab.`;
        return `Assign is not offered: the selection has ${s.bplCarriers.length} BPL carriers: ${s.bplCarriers.map((b) => `${b.name} (${b.count})`).join(', ')}. `
          + `An offering carrier belongs to one BPL carrier (FR-10).${this.baseView() ? ' Setting a base plan works for any new plans.' : ''}`;
      case 'going': return `Confirmed plans end on ${this.lastDay()}, the last day of the current plan year, at activation. One request for all selected plans; all change or none.`;
      case 'continuing': return `Ended plans end on ${this.lastDay()} at activation; one reason for all (BR-07, FR-12).`;
      case 'mixed': return 'No action fits every selected plan. Narrow the selection by class.';
    }
  });
}
