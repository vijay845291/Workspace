import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { QuarterScope } from '../../core/models';
import { PagePanel } from '../../shared/page-panel';
import { ScopeBar } from '../../shared/scope-bar';
import { TabbedTable } from '../../shared/table/tabbed-table';
import { LiveScopeFacade, scopeFromQuery } from './live-scope.facade';
import { PlansFacade } from './plans.facade';

/**
 * Plans (read only): full plans, bundle plans, default plans and base to regional plan mappings of one exchange,
 * quarter and plan year (FR-46). The scope lives in the query parameters, so a Live tile of the offering overview
 * opens this page on its quarter.
 */
@Component({
  selector: 'app-plans-page',
  imports: [PagePanel, ScopeBar, TabbedTable, RouterLink],
  providers: [LiveScopeFacade, PlansFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    .more { margin-top: 14px; font-size: 13px; color: var(--ro-muted); }
    .more a { color: var(--ro-primary); }
  `,
  template: `
    <app-page-panel title="Plans">
      <app-scope-bar [exchanges]="scope.exchanges()" [years]="scope.years()" [scope]="scope.scope()" [status]="scope.status()"
                     [activationSetupId]="scope.activationSetupId()" [planOptions]="facade.planOptions()" [plan]="facade.plan()"
                     (scopeChange)="changeScope($event)" (planChange)="facade.plan.set($event)" />
      <app-tabbed-table label="Plan lists" [tabs]="facade.tabs()" [active]="facade.tab()" [columns]="facade.columns()" [rows]="facade.rows()"
                        [blockedMessage]="scope.blockedMessage()" [loading]="facade.loading() || !scope.scope()" [emptyText]="facade.plan() ? 'No records for plan ' + facade.plan() + '.' : 'No records for this quarter.'"
                        [stateKey]="scope.key()" [outsideFilter]="!!facade.plan()"
                        (tabChange)="facade.selectTab($event)" (clearedAll)="facade.plan.set('')" />
      <p class="more">To see what downstream products read on a given date, open <a routerLink="/active-plans">Active plans on a date</a>.</p>
    </app-page-panel>
  `,
})
export class PlansPage {
  protected readonly facade = inject(PlansFacade);
  protected readonly scope = inject(LiveScopeFacade);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  constructor() {
    this.route.queryParamMap.pipe(takeUntilDestroyed()).subscribe((q) => this.scope.open(scopeFromQuery(q)));
  }

  protected changeScope(scope: QuarterScope) {
    this.router.navigate([], { relativeTo: this.route, queryParams: scope });
  }
}
