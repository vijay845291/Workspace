import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { OfferingStatus, QuarterScope } from '../core/models';
import { OfferingStatusChip } from './offering-status';

/** An exchange with its OE quarters, in the order the offering lists them. */
export interface ExchangeOption { code: string; quarters: readonly string[]; }
/** A plan the picker can narrow the page to. */
export interface PlanOption { code: string; label: string; }

/**
 * Scope of a read-only screen: exchange, quarter and plan year, the quarter's status chip and a "Read only" marker;
 * optionally one plan picker (type-ahead) that narrows every tab. A plan applies once a full plan code is chosen
 * or the box is emptied.
 */
@Component({
  selector: 'app-scope-bar',
  imports: [OfferingStatusChip],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host { display: flex; flex-wrap: wrap; gap: 14px; align-items: center; margin-bottom: 18px; padding-right: 90px; }
    .field { position: relative; min-width: 170px; }
    .field.short { min-width: 110px; }
    .field.year { min-width: 120px; }
    .field.plan { min-width: 300px; }
    label { position: absolute; top: -8px; left: 10px; background: var(--surface); padding: 0 4px; font-size: 11.5px; color: var(--ro-muted); line-height: 1.2; }
    select, input { width: 100%; height: 44px; border: 1px solid var(--ro-line-strong); border-radius: 4px; padding: 0 12px; background: #fff; color: var(--text); font: inherit; }
    select:focus, input:focus { outline: 2px solid var(--ro-primary-soft); border-color: var(--ro-primary); }
    input:disabled { background: #f7f8fa; color: var(--ro-muted); }
    .note { color: var(--ro-muted); font-size: 12.5px; display: flex; align-items: center; gap: 8px; }
    .readonly { margin-left: auto; color: var(--ro-muted); font-size: 12.5px; display: inline-flex; align-items: center; gap: 6px; }
    @media (max-width: 960px) { :host { padding-right: 0; } .field, .field.plan { min-width: 0; flex: 1 1 160px; } }
  `,
  template: `
    <div class="field">
      <label [for]="ids.exchange">Exchange</label>
      <select [id]="ids.exchange" (change)="pickExchange(exchangeBox.value)" #exchangeBox>
        @for (e of exchanges(); track e.code) { <option [value]="e.code" [selected]="e.code === scope()?.exchange">{{ e.code }}</option> }
      </select>
    </div>
    <div class="field short">
      <label [for]="ids.quarter">Quarter</label>
      <select [id]="ids.quarter" (change)="pickQuarter(quarterBox.value)" #quarterBox>
        @for (q of quarters(); track q) { <option [value]="q" [selected]="q === scope()?.quarter">{{ q }}</option> }
      </select>
    </div>
    <div class="field year">
      <label [for]="ids.year">Plan year</label>
      <select [id]="ids.year" (change)="pickYear(yearBox.value)" #yearBox>
        @for (y of years(); track y) { <option [value]="y" [selected]="y === scope()?.planYear">{{ y }}</option> }
      </select>
    </div>
    @if (planOptions(); as plans) {
      <div class="field plan">
        <label [for]="ids.plan">Plan (applies to every tab)</label>
        <input #planBox [id]="ids.plan" type="text" [attr.list]="ids.planList" autocomplete="off" placeholder="Type a plan code or name"
               [value]="plan()" [disabled]="!plans.length" (input)="typedPlan(planBox.value)">
        <datalist [id]="ids.planList">
          @for (p of plans; track p.code) { <option [value]="p.code">{{ p.label }}</option> }
        </datalist>
      </div>
    }
    @if (status(); as s) {
      <span class="note"><app-offering-status [status]="s" />@if (activationSetupId(); as id) { setup #{{ id }} }</span>
    }
    <span class="readonly">
      <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><rect x="4" y="11" width="16" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/></svg>Read only
    </span>
  `,
})
export class ScopeBar {
  readonly exchanges = input.required<readonly ExchangeOption[]>();
  readonly years = input.required<readonly number[]>();
  readonly scope = input.required<QuarterScope | null>();
  readonly status = input<OfferingStatus | null>(null);
  /** The setup that activated the quarter's plan year, when there is one. */
  readonly activationSetupId = input<number | null>(null);
  /** Null: no plan picker. */
  readonly planOptions = input<readonly PlanOption[] | null>(null);
  readonly plan = input('');
  readonly scopeChange = output<QuarterScope>();
  readonly planChange = output<string>();

  private static nextId = 1;
  private readonly uid = ScopeBar.nextId++;
  protected readonly ids = {
    exchange: `scope-${this.uid}-exchange`, quarter: `scope-${this.uid}-quarter`, year: `scope-${this.uid}-year`,
    plan: `scope-${this.uid}-plan`, planList: `scope-${this.uid}-plans`,
  };
  protected readonly quarters = computed(() => this.exchanges().find((e) => e.code === this.scope()?.exchange)?.quarters ?? []);
  private readonly planCodes = computed(() => new Set((this.planOptions() ?? []).map((p) => p.code)));

  protected pickExchange(exchange: string) {
    const s = this.scope();
    const quarters = this.exchanges().find((e) => e.code === exchange)?.quarters ?? [];
    if (s && quarters.length) this.scopeChange.emit({ ...s, exchange, quarter: quarters[0] });
  }

  protected pickQuarter(quarter: string) {
    const s = this.scope();
    if (s) this.scopeChange.emit({ ...s, quarter });
  }

  protected pickYear(year: string) {
    const s = this.scope();
    if (s) this.scopeChange.emit({ ...s, planYear: Number(year) });
  }

  protected typedPlan(text: string) {
    const code = text.trim().toUpperCase();
    if (code === '' || this.planCodes().has(code)) this.planChange.emit(code);
  }
}
