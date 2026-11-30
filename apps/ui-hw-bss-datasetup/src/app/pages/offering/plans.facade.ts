import { Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { Observable, forkJoin, map, of, switchMap } from 'rxjs';
import { OfferedPlanApi } from '../../core/api/offered-plan.api';
import { PlanYearApi } from '../../core/api/plan-year.api';
import { IDLE, Load, dataOf, tracked } from '../../core/load';
import { QuarterScope } from '../../core/models';
import { PlanOption } from '../../shared/scope-bar';
import { GridTab } from '../../shared/table/table.model';
import { LiveScopeFacade } from './live-scope.facade';
import { PLAN_TABS, PlanTab, PlansContext, PlansData } from './plans.adapter';

/**
 * Plans page (read only, FR-46): the live plans of one exchange, quarter and plan year in four tabs,
 * narrowed by one plan picker. Nothing is read for a quarter that is not LIVE (BR-06).
 */
@Injectable()
export class PlansFacade {
  private readonly planApi = inject(OfferedPlanApi);
  private readonly planYearApi = inject(PlanYearApi);
  readonly scope = inject(LiveScopeFacade);

  readonly tab = signal<PlanTab>('full');
  /** The chosen plan code, '' for all plans. */
  readonly plan = signal('');
  private readonly load = signal<Load<PlansData>>(IDLE);

  readonly loading = computed(() => this.load().state === 'loading');
  private readonly context = computed(() => {
    const data = dataOf(this.load());
    return data ? new PlansContext(data) : null;
  });
  private readonly chosenPlan = computed(() => this.context()?.data.plans.find((p) => p.code === this.plan()) ?? null);
  readonly planOptions = computed<PlanOption[]>(() => {
    const ctx = this.context();
    return ctx ? ctx.data.plans.map((p) => ({ code: p.code, label: `${p.name} · ${ctx.carrierOf(p)}` })) : [];
  });
  /** Rows of every tab, narrowed to the chosen plan. */
  private readonly rowsByTab = computed(() => {
    const ctx = this.context();
    const plan = this.chosenPlan();
    return new Map(PLAN_TABS.map((t) => [t.id, ctx ? t.rows(ctx, plan) : []]));
  });
  readonly tabs = computed<GridTab[]>(() => {
    const ready = !!this.context();
    return PLAN_TABS.map((t) => ({ id: t.id, label: t.label, count: ready ? this.rowsByTab().get(t.id)?.length ?? 0 : null }));
  });
  private readonly spec = computed(() => PLAN_TABS.find((t) => t.id === this.tab()) ?? PLAN_TABS[0]);
  readonly columns = computed(() => this.spec().columns);
  readonly rows = computed(() => this.rowsByTab().get(this.spec().id) ?? []);
  constructor() {
    toObservable(this.scope.liveScope).pipe(
      switchMap((s): Observable<Load<PlansData>> => (s ? tracked(this.read(s)) : of(IDLE))),
      takeUntilDestroyed(),
    ).subscribe((state) => {
      this.load.set(state);
      if (state.state !== 'ready') this.plan.set('');
    });
  }

  selectTab(id: string) {
    const known = PLAN_TABS.find((t) => t.id === id);
    if (known) this.tab.set(known.id);
  }

  /** The live plans and the bundles with the plans of each bundle. */
  private read(scope: QuarterScope): Observable<PlansData> {
    return forkJoin({ plans: this.planApi.live(scope), bundles: this.planYearApi.bundles(scope) }).pipe(
      switchMap(({ plans, bundles }) => {
        const perBundle = bundles.map((bundle) => this.planYearApi.bundlePlans(bundle.id, scope).pipe(map((rows) => rows.map((plan) => ({ bundle, plan })))));
        return (perBundle.length ? forkJoin(perBundle) : of([])).pipe(map((lists) => ({ plans, bundles, bundlePlans: lists.flat() })));
      }),
    );
  }
}
