import { ChangeDetectionStrategy, Component, computed, input, linkedSignal, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Decision, GoingAwayEntry, OfferingCarrier, PlanChange, PlanRegion, SetupPlan } from '../../core/models';
import { formatDate } from '../../core/labels';
import { SideDrawer } from '../../shared/side-drawer';

export interface DecisionChoice { decision: Decision; reason: string | null; }

/** Type-ahead suggestions start after this many characters (not a select of every plan). */
const SUGGEST_FROM = 2;
const SUGGESTIONS = 20;

/**
 * The drawer of one plan, by its class (design 4.3): edit a new plan with its regions and base plan (FR-11, FR-13),
 * decide a going-away plan (FR-12, BR-07), correct a new name or keep the current one (DD-6), or end a continuing
 * plan. Read only without the edit right.
 */
@Component({
  selector: 'app-plan-drawer',
  imports: [FormsModule, SideDrawer],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-side-drawer [heading]="heading()" [subheading]="plan().name" (closed)="closed.emit()">
      @if (mode() === 'continuing' && plan().previousBplCarrier) {
        <div class="notice warn">The BPL carrier changed from {{ plan().previousBplCarrier }} to {{ plan().bplCarrier }}. The plan keeps its offering carrier
          until carrier changes are handled (BR-15, open item OI-19).</div>
      }
      <dl class="ro-list">
        <dt>Plan ID</dt><dd class="mono">{{ plan().code }}</dd>
        <dt>Benefit type</dt><dd>{{ typeName() }}</dd>
        <dt>BPL carrier</dt><dd>{{ plan().bplCarrier ?? '—' }}</dd>
        <dt>Situs</dt><dd>{{ plan().situs }}</dd>
        @if (mode() === 'new') { <dt>Effective</dt><dd>{{ day(plan().effectiveDate) }} · no end date</dd> }
        @else { <dt>Offering carrier</dt><dd>{{ carrierName() || '—' }}</dd> }
        @if (entry(); as g) {
          <dt>Source</dt><dd>{{ g.source === 'MANUAL' ? 'Ended manually' : 'No longer in BPL' }}</dd>
          <dt>Ends on</dt><dd>@if (g.decision === 'CONFIRMED') { <strong>{{ lastDay() }}</strong> (the last day of the current plan year) } @else { — }</dd>
          @if (g.decidedBy) { <dt>Decided by</dt><dd>{{ g.decidedBy }} · {{ day(g.decidedAt) }}</dd> }
        }
      </dl>

      @switch (mode()) {
        @case ('new') {
          <label class="field"><span>Offering carrier</span>
            <select class="select" [disabled]="!canEdit()" [ngModel]="carrierId()" (ngModelChange)="carrierId.set($event)">
              @if (!plan().offeringCarrierId) { <option [ngValue]="null">Unresolved: choose a carrier</option> }
              @for (c of carriers(); track c.id) { <option [ngValue]="c.id">{{ c.name }}</option> }
            </select>
            <span class="hint">Only carriers of {{ plan().bplCarrier }} (FR-10).@if (!carriers().length) { None yet: add one on the Benefit types and carriers tab. }</span>
          </label>
          <h3 class="section-title">Plan</h3>
          <label class="field"><span>Name</span><input class="input" [disabled]="!canEdit()" [ngModel]="name()" (ngModelChange)="name.set($event)"></label>
          <label class="field"><span>Category</span><input class="input" maxlength="10" [disabled]="!canEdit()" [ngModel]="category()" (ngModelChange)="category.set($event)"></label>
          <div class="row">
            <label class="check"><input type="checkbox" [disabled]="!canEdit()" [ngModel]="wide()" (ngModelChange)="wide.set($event)"> Widely available</label>
            <label class="check"><input type="checkbox" [disabled]="!canEdit()" [ngModel]="exclusive()" (ngModelChange)="exclusive.set($event)"> Bundle exclusive</label>
          </div>
          <label class="field"><span>Associated plan (dependent or HSA)</span>
            <input class="input" [attr.list]="listId" placeholder="Type a plan ID or name" [disabled]="!canEdit()" [ngModel]="associated()" (ngModelChange)="associated.set($event)">
            <datalist [id]="listId">@for (p of suggestions(); track p.code) { <option [value]="p.code">{{ p.name }}</option> }</datalist>
            <span class="hint">Suggestions show after two characters. Leave empty for none.</span>
          </label>
          <fieldset class="field"><span>Regions (from {{ start() }})</span>
            @for (r of regions(); track $index; let i = $index) {
              <div class="row" style="flex-wrap: nowrap">
                <input class="input" style="width: 90px" placeholder="Region" [attr.aria-label]="'Region ' + (i + 1)" [disabled]="!canEdit()" [value]="r.region" (input)="setRegion(i, { region: text($event) })">
                <input class="input" placeholder="Sub-region (optional)" [attr.aria-label]="'Sub-region ' + (i + 1)" [disabled]="!canEdit()" [value]="r.subRegion ?? ''" (input)="setRegion(i, { subRegion: text($event) || null })">
                <label class="check"><input type="checkbox" [disabled]="!canEdit()" [checked]="!!r.mandatory" (change)="setRegion(i, { mandatory: checked($event) })"> Mandatory</label>
                @if (canEdit()) { <button type="button" class="icon-btn" [attr.aria-label]="'Remove region ' + (i + 1)" (click)="removeRegion(i)">×</button> }
              </div>
            } @empty { <span class="small muted">No region. Every new plan needs at least one (REG-01).</span> }
            @if (canEdit()) { <button type="button" class="btn sm" style="align-self: flex-start" (click)="addRegion()">Add region</button> }
          </fieldset>
          <h3 class="section-title">Base plan mapping (FR-13)</h3>
          <label class="field"><span>Base plan code</span><input class="input mono" maxlength="32" [disabled]="!canEdit()" [ngModel]="baseCode()" (ngModelChange)="baseCode.set($event)"></label>
          <label class="field"><span>Base plan description</span><input class="input" maxlength="255" [disabled]="!canEdit()" [ngModel]="baseDesc()" (ngModelChange)="baseDesc.set($event)"></label>
          <label class="field"><span>Offering plan description</span><input class="input" maxlength="255" [disabled]="!canEdit()" [ngModel]="offerDesc()" (ngModelChange)="offerDesc.set($event)"></label>
          @if (problem(); as p) { <p class="hint err" role="alert">{{ p }}</p> }
        }
        @case ('going') {
          <fieldset class="field" [disabled]="!canEdit()"><span>Decision</span>
            <label class="radio"><input type="radio" name="decision" [checked]="decision() === 'PENDING'" (change)="decision.set('PENDING')"> Pending</label>
            <label class="radio"><input type="radio" name="decision" [checked]="decision() === 'CONFIRMED'" (change)="decision.set('CONFIRMED')"> Confirm: the plan ends on {{ lastDay() }} at activation</label>
            <label class="radio"><input type="radio" name="decision" [checked]="decision() === 'KEPT'" (change)="decision.set('KEPT')"> Keep: the plan continues (reason required)</label>
          </fieldset>
          <label class="field"><span>Reason</span><textarea class="textarea" [disabled]="!canEdit()" [ngModel]="reason()" (ngModelChange)="reason.set($event)"></textarea>
            <span class="hint" [class.err]="decision() === 'KEPT' && !reason().trim()">Required to keep a plan (BR-07, AC-17).</span></label>
        }
        @case ('renamed') {
          <dl class="ro-list"><dt>Current name</dt><dd>{{ plan().name }}</dd></dl>
          <label class="field"><span>New name (from {{ start() }})</span><input class="input" [disabled]="!canEdit()" [ngModel]="newName()" (ngModelChange)="newName.set($event)">
            <span class="hint">The new name applies from the plan-year start date; the plan is not ended (BR-05). Completing Phase 03 records the acceptance.</span></label>
        }
        @case ('continuing') {
          @if (canEdit()) {
            <h3 class="section-title">End this plan</h3>
            <label class="field"><span>Reason</span><textarea class="textarea" [ngModel]="reason()" (ngModelChange)="reason.set($event)"></textarea>
              <span class="hint">The plan ends on {{ lastDay() }} at activation (BR-07, FR-12).</span></label>
          }
        }
      }

      <div footer>
        @if (canEdit()) {
          @switch (mode()) {
            @case ('new') {
              <button type="button" class="btn" (click)="closed.emit()">Cancel</button>
              <button type="button" class="btn primary" [disabled]="busy() || !!problem() || !hasChanges()" (click)="save.emit(change())">Save</button>
            }
            @case ('going') {
              @if (entry()?.source === 'MANUAL') { <button type="button" class="btn danger" [disabled]="busy()" (click)="removeGoing.emit()">Remove from going away</button> }
              <button type="button" class="btn" (click)="closed.emit()">Cancel</button>
              <button type="button" class="btn primary" [disabled]="busy() || (decision() === 'KEPT' && !reason().trim())" (click)="decide.emit({ decision: decision(), reason: reason().trim() || null })">Save decision</button>
            }
            @case ('renamed') {
              <button type="button" class="btn" [disabled]="busy()" (click)="rename.emit(plan().name)">Keep the current name</button>
              <button type="button" class="btn" (click)="closed.emit()">Cancel</button>
              <button type="button" class="btn primary" [disabled]="busy() || !newName().trim()" (click)="rename.emit(newName())">Save new name</button>
            }
            @case ('continuing') {
              <button type="button" class="btn" (click)="closed.emit()">Cancel</button>
              <button type="button" class="btn danger" [disabled]="busy() || !reason().trim()" (click)="end.emit(reason())">End this plan</button>
            }
          }
        } @else { <button type="button" class="btn" (click)="closed.emit()">Close</button> }
      </div>
    </app-side-drawer>
  `,
})
export class PlanDrawer {
  readonly plan = input.required<SetupPlan>();
  readonly entry = input<GoingAwayEntry | null>(null);
  /** The offering carriers of the plan's BPL carrier. */
  readonly carriers = input.required<readonly OfferingCarrier[]>();
  readonly carrierName = input('');
  readonly typeName = input.required<string>();
  /** Plans that can be an associated plan: active in the quarter and not going away (PLN-04). */
  readonly associable = input.required<readonly SetupPlan[]>();
  readonly canEdit = input(false);
  readonly busy = input(false);
  readonly start = input.required<string>();
  readonly lastDay = input.required<string>();
  readonly save = output<PlanChange>();
  readonly decide = output<DecisionChoice>();
  readonly rename = output<string>();
  readonly end = output<string>();
  readonly removeGoing = output<void>();
  readonly closed = output<void>();

  private static nextId = 1;
  protected readonly listId = `associated-plans-${PlanDrawer.nextId++}`;
  protected readonly day = formatDate;

  protected readonly mode = computed(() => {
    const p = this.plan();
    if (this.entry()) return 'going';
    if (p.classification === 'NEW') return 'new';
    return p.classification === 'CONTINUING_RENAMED' ? 'renamed' : 'continuing';
  });
  protected readonly heading = computed(() => ({ new: 'New plan', going: 'Going away', renamed: 'Renamed plan', continuing: 'Continuing plan' })[this.mode()] + ' ' + this.plan().code);

  protected readonly carrierId = linkedSignal<number | null>(() => this.plan().offeringCarrierId ?? null);
  protected readonly name = linkedSignal(() => this.plan().name);
  protected readonly category = linkedSignal(() => this.plan().planCategoryCode ?? '');
  protected readonly wide = linkedSignal(() => !!this.plan().widelyAvailable);
  protected readonly exclusive = linkedSignal(() => !!this.plan().bundleExclusive);
  protected readonly associated = linkedSignal(() => this.plan().associatedPlanCode ?? '');
  protected readonly regions = linkedSignal<PlanRegion[]>(() => (this.plan().regions ?? []).map((r) => ({ ...r })));
  protected readonly baseCode = linkedSignal(() => this.plan().baseMapping?.basePlanCode ?? '');
  protected readonly baseDesc = linkedSignal(() => this.plan().baseMapping?.basePlanDescription ?? '');
  protected readonly offerDesc = linkedSignal(() => this.plan().baseMapping?.offeringPlanDescription ?? '');
  protected readonly decision = linkedSignal<Decision>(() => this.entry()?.decision ?? 'PENDING');
  protected readonly reason = linkedSignal(() => this.entry()?.reason ?? '');
  protected readonly newName = linkedSignal(() => this.plan().newName ?? '');

  protected readonly suggestions = computed(() => {
    const q = this.associated().trim().toLowerCase();
    if (q.length < SUGGEST_FROM) return [];
    const self = this.plan().code;
    return this.associable().filter((p) => p.code !== self && (p.code.toLowerCase().includes(q) || p.name.toLowerCase().includes(q))).slice(0, SUGGESTIONS);
  });

  protected readonly problem = computed(() => {
    if (!this.name().trim()) return 'Enter a name.';
    if (this.regions().some((r) => !r.region.trim())) return 'Every region row needs a region, or remove the row.';
    if (this.plan().baseMapping && !this.baseCode().trim()) return 'Enter the base plan code.';
    return '';
  });

  /** Only the fields that changed, so the audit shows what the user changed. */
  protected readonly change = computed<PlanChange>(() => {
    const p = this.plan();
    const change: PlanChange = {};
    const carrierId = this.carrierId();
    if (carrierId && carrierId !== p.offeringCarrierId) change.offeringCarrierId = carrierId;
    if (this.name().trim() !== p.name) change.name = this.name().trim();
    if (this.category().trim() !== (p.planCategoryCode ?? '')) change.planCategoryCode = this.category().trim();
    if (this.wide() !== !!p.widelyAvailable) change.widelyAvailable = this.wide();
    if (this.exclusive() !== !!p.bundleExclusive) change.bundleExclusive = this.exclusive();
    if (this.associated().trim() !== (p.associatedPlanCode ?? '')) change.associatedPlanCode = this.associated().trim();
    const regions = this.regions().map((r) => ({ region: r.region.trim(), subRegion: r.subRegion?.trim() || null, mandatory: !!r.mandatory }));
    const before = (p.regions ?? []).map((r) => ({ region: r.region, subRegion: r.subRegion ?? null, mandatory: !!r.mandatory }));
    if (JSON.stringify(regions) !== JSON.stringify(before)) change.regions = regions;
    const m = p.baseMapping;
    if (this.baseCode().trim() !== (m?.basePlanCode ?? '') || this.baseDesc().trim() !== (m?.basePlanDescription ?? '') || this.offerDesc().trim() !== (m?.offeringPlanDescription ?? '')) {
      change.baseMapping = { basePlanCode: this.baseCode().trim(), basePlanDescription: this.baseDesc().trim(), offeringPlanDescription: this.offerDesc().trim() };
    }
    return change;
  });
  protected readonly hasChanges = computed(() => Object.keys(this.change()).length > 0);

  protected text(event: Event) { return (event.target as HTMLInputElement).value; }
  protected checked(event: Event) { return (event.target as HTMLInputElement).checked; }

  protected setRegion(index: number, patch: Partial<PlanRegion>) {
    this.regions.update((list) => list.map((r, i) => (i === index ? { ...r, ...patch } : r)));
  }
  protected addRegion() { this.regions.update((list) => [...list, { region: this.plan().situs, subRegion: null, mandatory: false }]); }
  protected removeRegion(index: number) { this.regions.update((list) => list.filter((_, i) => i !== index)); }
}
