import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { ChecksState, isBlocking, isWarning, lastRun, rowValues } from '../core/checks';
import { CheckResult, Phase } from '../core/models';

export interface PlanLink { checkId: string; planCodes: string[]; }
export interface CarrierLink { checkId: string; bplCarriers: string[]; }

const SHOWN_ROWS = 5;

/** Where a line's link leads: another tab, the plans it names, or the BPL carriers it names. */
type LineLink =
  | { kind: 'tab'; label: string }
  | { kind: 'plans'; label: string; planCodes: string[] }
  | { kind: 'carriers'; label: string; bplCarriers: string[] };
interface Line { check: CheckResult; link: LineLink | null; }

const time = (d: Date) => d.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });

/**
 * The checks of one phase at the top of a work tab (FR-21): what blocks the phase, with links that filter the
 * table to the records to fix; passing checks and warnings collapsed below. Red only for blocking items.
 */
@Component({
  selector: 'app-blocker-panel',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section [class]="'blockers ' + tone()" [id]="'blockers-' + phase()" aria-live="polite" [attr.aria-busy]="state().state === 'running'">
      <div class="bl-head">
        <span class="bl-title">{{ title() }}</span>
        <span class="bl-time">
          @if (state().state === 'running') { <span class="spin" aria-hidden="true"></span>Checking… }
          @else if (run(); as r) { Checked {{ time(r.at) }} }
          @else if (state().state === 'failed') { The checks could not run }
          @else { Not checked yet }
          <button type="button" class="btn sm" [disabled]="state().state === 'running'" (click)="recheck.emit()">Re-check</button>
        </span>
      </div>
      @if (blocking().length) {
        <ul class="bl-list">
          @for (l of blocking(); track l.check.checkId) {
            <li>
              <span class="rid">{{ l.check.checkId }}</span>
              <span>{{ l.check.description }}</span>
              @if (l.check.result === 'ERROR') { <span class="muted">Rule could not run: ask an Admin</span> }
              @else if (l.check.rowCount) { <span class="bl-n">({{ l.check.rowCount.toLocaleString('en-US') }})</span> }
              @if (l.link; as k) { <button type="button" class="link" (click)="follow(l.check, k)">{{ k.label }}</button> }
              @if (rowsOf(l.check).length) {
                <ul class="bl-rows">
                  @for (r of rowsOf(l.check); track $index) { <li>{{ rowText(r) }}</li> }
                  @if (l.check.rowCount > rowsOf(l.check).length) { <li class="muted">and {{ l.check.rowCount - rowsOf(l.check).length }} more</li> }
                </ul>
              }
            </li>
          }
        </ul>
      }
      @if (run()) {
        <details class="passes">
          <summary>{{ passing().length }} blocking check{{ passing().length === 1 ? '' : 's' }} pass ·
            {{ warnings().length ? warnings().length + ' warning' + (warnings().length === 1 ? '' : 's') : 'no warnings' }}</summary>
          <ul>
            @for (l of warnings(); track l.check.checkId) {
              <li class="warn"><span class="rid">{{ l.check.checkId }}</span> {{ l.check.description }}
                @if (l.check.rowCount) { ({{ l.check.rowCount }}) }
                @if (l.link; as k) { <button type="button" class="link" (click)="follow(l.check, k)">{{ k.label }}</button> }
                @if (rowsOf(l.check).length) {
                  <ul class="bl-rows">
                    @for (r of rowsOf(l.check); track $index) { <li>{{ rowText(r) }}</li> }
                    @if (l.check.rowCount > rowsOf(l.check).length) { <li class="muted">and {{ l.check.rowCount - rowsOf(l.check).length }} more</li> }
                  </ul>
                }</li>
            }
            @for (c of passing(); track c.checkId) { <li><span class="rid">{{ c.checkId }}</span> {{ c.description }}</li> }
          </ul>
        </details>
      }
    </section>
  `,
})
export class BlockerPanel {
  readonly phase = input.required<Phase>();
  readonly state = input.required<ChecksState>();
  /** Rule-ID prefixes whose records are fixed on this tab; other rules link to `otherTab`. */
  readonly localRules = input.required<readonly string[]>();
  readonly otherTab = input('');
  readonly recheck = output<void>();
  readonly showPlans = output<PlanLink>();
  readonly showCarriers = output<CarrierLink>();
  readonly openRule = output<string>();

  protected readonly time = time;
  protected readonly run = computed(() => lastRun(this.state()));
  private readonly lines = computed<Line[]>(() => (this.run()?.report.checks ?? []).map((check) => ({ check, link: this.linkOf(check) })));
  protected readonly blocking = computed(() => this.lines().filter((l) => isBlocking(l.check)));
  protected readonly warnings = computed(() => this.lines().filter((l) => isWarning(l.check)));
  protected readonly passing = computed(() => this.lines().map((l) => l.check).filter((c) => c.severity === 'BLOCKING' && c.result === 'PASS'));
  protected readonly tone = computed(() => (!this.run() ? '' : this.blocking().length ? 'bad' : 'ok'));
  protected readonly title = computed(() => {
    const n = this.phase().slice(1);
    const b = this.blocking().length;
    if (!this.run()) return `Phase ${n} checks`;
    return b ? `${b} check${b === 1 ? ' blocks' : 's block'} Phase ${n}` : `All Phase ${n} checks pass`;
  });

  /** The first rows a check names, so the user sees which records and values to fix. */
  protected rowsOf(check: CheckResult): Record<string, unknown>[] {
    return check.result === 'PASS' ? [] : (check.rows ?? []).slice(0, SHOWN_ROWS);
  }

  /**
   * One row in plain words: its text and number values in the order the rule selects them; an id is shown only when the row has no name.
   * Rules name the readable values first (for example the carrier name, then the plan code).
   */
  protected rowText(row: Record<string, unknown>): string {
    const named = Object.keys(row).some((k) => k.endsWith('Name'));
    return Object.entries(row)
      .filter(([k, v]) => v !== null && v !== undefined && v !== '' && (typeof v === 'string' || typeof v === 'number')
        && !(named && k.endsWith('Id')))
      .map(([k, v]) => (k.endsWith('Id') ? `#${v}` : String(v)))
      .join(' · ');
  }

  protected follow(check: CheckResult, link: LineLink) {
    if (link.kind === 'tab') this.openRule.emit(check.checkId);
    else if (link.kind === 'plans') this.showPlans.emit({ checkId: check.checkId, planCodes: link.planCodes });
    else this.showCarriers.emit({ checkId: check.checkId, bplCarriers: link.bplCarriers });
  }

  private linkOf(check: CheckResult): LineLink | null {
    if (check.result === 'PASS') return null;
    if (!this.localRules().includes(check.checkId.slice(0, 3))) return this.otherTab() ? { kind: 'tab', label: `Open ${this.otherTab()}` } : null;
    const planCodes = rowValues(check, 'planCode');
    if (planCodes.length) return { kind: 'plans', label: `Show ${planCodes.length.toLocaleString('en-US')} plan${planCodes.length === 1 ? '' : 's'}`, planCodes };
    const bplCarriers = rowValues(check, 'bplCarrier');
    return bplCarriers.length ? { kind: 'carriers', label: `Show ${bplCarriers.join(', ')}`, bplCarriers } : null;
  }
}
