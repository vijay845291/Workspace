import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { QuarterScope } from '../../core/models';
import { ConfigGroup } from '../../shared/config-group';
import { PagePanel } from '../../shared/page-panel';
import { ScopeBar } from '../../shared/scope-bar';
import { LiveScopeFacade, scopeFromQuery } from './live-scope.facade';
import { RulesConfigsFacade } from './rules-configs.facade';

/** Rules and configs (read only): the live plan-year configuration of one exchange, quarter and plan year (FR-46, D-31). */
@Component({
  selector: 'app-rules-configs-page',
  imports: [PagePanel, ScopeBar, ConfigGroup],
  providers: [LiveScopeFacade, RulesConfigsFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-panel title="Rules and configs">
      <app-scope-bar [exchanges]="scope.exchanges()" [years]="scope.years()" [scope]="scope.scope()" [status]="scope.status()"
                     [activationSetupId]="scope.activationSetupId()" (scopeChange)="changeScope($event)" />
      @if (scope.blockedMessage(); as blocked) {
        <div class="empty">{{ blocked }}</div>
      } @else if (facade.loading() || !scope.scope()) {
        <div class="empty">Loading…</div>
      } @else {
        <nav class="tabs" style="padding: 0 20px" aria-label="Configuration screens">
          @for (t of facade.tabs(); track t.key) {
            <button type="button" [class.active]="t.key === facade.group().key" [attr.aria-current]="t.key === facade.group().key ? 'true' : null"
                    (click)="facade.selectGroup(t.key)">
              {{ t.title }}@if (t.count !== null) { <span class="badge" style="background: var(--grey-bg); color: var(--muted)">{{ t.count }}</span> }
            </button>
          }
        </nav>
        @if (facade.view(); as v) {
          <app-config-group [view]="v" [def]="facade.group()" [display]="facade.display" [selectedId]="facade.selectedId()"
                            (select)="facade.selectedId.set($event)" />
        }
      }
    </app-page-panel>
  `,
})
export class RulesConfigsPage {
  protected readonly facade = inject(RulesConfigsFacade);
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
