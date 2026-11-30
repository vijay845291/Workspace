import { Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { Observable, forkJoin, map, of, switchMap } from 'rxjs';
import { BenefitTypeApi } from '../../core/api/benefit-type.api';
import { CarrierApi } from '../../core/api/carrier.api';
import { calls } from '../../core/calls';
import { ConfigColumn, ConfigGroupKey, ConfigGroups, ConfigViews, RefOption, configRefs, displayCell } from '../../core/config-groups';
import { CONFIG_GROUPS, ConfigGroupDef, configGroup } from '../../core/labels';
import { IDLE, Load, dataOf, tracked } from '../../core/load';
import { QuarterScope } from '../../core/models';
import { LiveScopeFacade } from './live-scope.facade';

interface LiveConfig { views: ConfigViews; carriers: RefOption[]; }

/**
 * Rules and configs page (read only, FR-46): the six configuration screens of Phase 04 for one exchange, quarter and plan
 * year, as in effect on the plan year's first day. Nothing is read for a quarter that is not LIVE (BR-06).
 */
@Injectable()
export class RulesConfigsFacade {
  private readonly groups = inject(ConfigGroups);
  private readonly carrierApi = inject(CarrierApi);
  private readonly benefitTypeApi = inject(BenefitTypeApi);
  private readonly call = calls();
  readonly scope = inject(LiveScopeFacade);

  private readonly requested = signal<ConfigGroupKey>('rule-sets');
  readonly selectedId = signal<number | null>(null);
  private readonly benefitTypes = signal<RefOption[]>([]);
  private readonly load = signal<Load<LiveConfig>>(IDLE);

  readonly loading = computed(() => this.load().state === 'loading');
  private readonly data = computed(() => dataOf(this.load()));
  readonly group = computed<ConfigGroupDef>(() => configGroup(this.requested()) ?? CONFIG_GROUPS[1]);
  readonly view = computed(() => this.data()?.views[this.group().key] ?? null);
  readonly tabs = computed(() => CONFIG_GROUPS.map((g) => ({ key: g.key, title: g.title, count: this.data()?.views[g.key]?.items.length ?? null })));
  private readonly refs = computed(() => {
    const d = this.data();
    return d ? configRefs(d.views, d.carriers, this.benefitTypes()) : {};
  });
  readonly display = (column: ConfigColumn, value: unknown): string => displayCell(this.refs(), column, value);

  constructor() {
    this.call(this.benefitTypeApi.list(), (ts) => this.benefitTypes.set(ts.map((t) => ({ value: t.code, label: `${t.code} – ${t.name}` }))));
    toObservable(this.scope.liveScope).pipe(
      switchMap((s): Observable<Load<LiveConfig>> => (s ? tracked(this.read(s)) : of(IDLE))),
      takeUntilDestroyed(),
    ).subscribe((state) => this.load.set(state));
  }

  selectGroup(key: ConfigGroupKey) {
    this.requested.set(key);
    this.selectedId.set(null);
  }

  private read(scope: QuarterScope): Observable<LiveConfig> {
    return forkJoin({ views: this.groups.readAll(scope), carriers: this.carrierApi.list(scope) }).pipe(
      map(({ views, carriers }) => ({ views, carriers: carriers.map((c) => ({ value: c.id, label: c.name })) })),
    );
  }
}
