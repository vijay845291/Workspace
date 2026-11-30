import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { PagePanel } from '../../shared/page-panel';
import { OfferingOverviewFacade } from './offering-overview.facade';
import { OfferingTileCard } from './offering-tile';

/**
 * Offering overview (FR-46, AC-56): pick a plan year; one tile per exchange and quarter shows Live with its counts and
 * activation, Setup in progress, or Not set up. A Live tile opens Plans for that quarter.
 */
@Component({
  selector: 'app-offering-overview',
  imports: [PagePanel, OfferingTileCard, RouterLink],
  providers: [OfferingOverviewFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    .filters { display: flex; gap: 14px; margin-bottom: 18px; padding-right: 90px; }
    .field { position: relative; min-width: 170px; }
    label { position: absolute; top: -8px; left: 10px; background: var(--surface); padding: 0 4px; font-size: 11.5px; color: var(--ro-muted); line-height: 1.2; }
    select { width: 100%; height: 44px; border: 1px solid var(--ro-line-strong); border-radius: 4px; padding: 0 12px; background: #fff; color: var(--text); font: inherit; }
    select:focus { outline: 2px solid var(--ro-primary-soft); border-color: var(--ro-primary); }
    ul { list-style: none; margin: 0; padding: 0; display: grid; grid-template-columns: repeat(auto-fill, minmax(250px, 1fr)); gap: 14px; }
    .tile { display: block; height: 100%; border: 1px solid var(--ro-line); border-radius: var(--ro-radius); padding: 16px; background: #fff; color: var(--text); }
    a.tile:hover { border-color: #b9c8e3; text-decoration: none; color: var(--text); box-shadow: 0 2px 8px rgba(43, 95, 180, 0.08); }
    a.tile:focus-visible { outline: 2px solid var(--ro-primary); outline-offset: 2px; }
    .state { text-align: center; padding: 40px 0; color: var(--ro-muted); }
    @media (max-width: 960px) { .filters { padding-right: 0; } }
  `,
  template: `
    <app-page-panel title="Offering overview">
      <div class="filters">
        <div class="field">
          <label for="overview-year">Plan year</label>
          <select id="overview-year" #year (change)="pickYear(year.value)">
            @for (y of facade.years(); track y) { <option [value]="y" [selected]="y === facade.offerings()?.planYear">{{ y }}</option> }
          </select>
        </div>
      </div>
      @if (facade.offerings(); as o) {
        <ul aria-label="Exchanges and quarters">
          @for (t of o.tiles; track t.exchange + t.quarter) {
            <li>
              @if (t.status === 'LIVE') {
                <a class="tile" routerLink="/plans" [queryParams]="{ exchange: t.exchange, quarter: t.quarter, planYear: t.planYear }"
                   [attr.aria-label]="t.exchange + ' ' + t.quarter + ' is live: open its plans'"><app-offering-tile [tile]="t" /></a>
              } @else {
                <div class="tile"><app-offering-tile [tile]="t" /></div>
              }
            </li>
          }
        </ul>
      } @else {
        <div class="state" role="status">Loading…</div>
      }
    </app-page-panel>
  `,
})
export class OfferingOverview {
  protected readonly facade = inject(OfferingOverviewFacade);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  constructor() {
    this.route.queryParamMap.pipe(takeUntilDestroyed()).subscribe((q) => {
      const year = Number(q.get('planYear'));
      this.facade.show(Number.isInteger(year) && year > 0 ? year : null);
    });
  }

  protected pickYear(year: string) {
    this.router.navigate([], { relativeTo: this.route, queryParams: { planYear: year } });
  }
}
