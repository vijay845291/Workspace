import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { OfferingTile } from '../../core/models';
import { OfferingStatusChip } from '../../shared/offering-status';
import { DayPipe } from '../../shared/pipes';

/** Content of one exchange-and-quarter tile: status, plan-year dates, and for a Live quarter its activation and counts (FR-46). */
@Component({
  selector: 'app-offering-tile',
  imports: [OfferingStatusChip, DayPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host { display: flex; flex-direction: column; gap: 8px; height: 100%; }
    .head { display: flex; align-items: center; gap: 10px; }
    .head app-offering-status { margin-left: auto; }
    .icon { width: 40px; height: 40px; border-radius: 50%; background: var(--ro-primary-soft); color: var(--ro-primary); display: grid; place-items: center; flex: none; }
    .overline { font-size: 11.5px; letter-spacing: 0.05em; text-transform: uppercase; color: var(--ro-muted); font-weight: 600; }
    .code { font-size: 20px; font-weight: 600; line-height: 1.1; }
    .dates { color: var(--ro-muted); font-size: 13px; }
    .activation { color: var(--ro-muted); font-size: 12px; }
    .counts { display: grid; grid-template-columns: repeat(4, 1fr); gap: 4px; border-top: 1px solid var(--ro-line); padding-top: 10px; margin-top: auto; }
    .counts b { display: block; font-size: 15px; }
    .counts span { color: var(--ro-muted); font-size: 11.5px; }
    .note { color: var(--ro-muted); font-size: 12.5px; margin-top: auto; border-top: 1px solid var(--ro-line); padding-top: 10px; }
  `,
  template: `
    @let t = tile();
    <div class="head">
      <span class="icon" aria-hidden="true"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3l8 4v5c0 5-3.5 8-8 9-4.5-1-8-4-8-9V7z"/></svg></span>
      <div><div class="overline">{{ t.exchange }}</div><div class="code">{{ t.quarter }}</div></div>
      <app-offering-status [status]="t.status" />
    </div>
    @if (t.planYearStart) { <div class="dates">Plan year {{ t.planYearStart | day }} – {{ t.planYearEnd | day }}</div> }
    @switch (t.status) {
      @case ('LIVE') {
        @if (t.activation; as a) {
          <div class="activation">Activated by setup #{{ a.setupId }}@if (a.approvedBy) { · approved by {{ a.approvedBy }}, {{ a.approvedAt | day }} }</div>
        } @else { <div class="activation">Not activated by a setup (migrated data)</div> }
        @if (t.counts; as c) {
          <div class="counts">
            <div><b>{{ c.plans }}</b><span>Plans</span></div><div><b>{{ c.carriers }}</b><span>Carriers</span></div>
            <div><b>{{ c.bundles }}</b><span>Bundles</span></div><div><b>{{ c.rules }}</b><span>Rules</span></div>
          </div>
        }
      }
      @case ('IN_SETUP') { <div class="note">Setup in progress; shown after activation.</div> }
      @default { <div class="note">No {{ t.planYear }} plan year yet.</div> }
    }
  `,
})
export class OfferingTileCard {
  readonly tile = input.required<OfferingTile>();
}
