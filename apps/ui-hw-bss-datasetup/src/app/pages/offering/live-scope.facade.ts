import { Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EMPTY, Subject, catchError, map, of, switchMap } from 'rxjs';
import { OfferingApi } from '../../core/api/offering.api';
import { Offerings, QuarterScope } from '../../core/models';
import { ExchangeOption } from '../../shared/scope-bar';

/**
 * The exchange, quarter and plan year a read-only screen shows, with the quarter's status from /offerings.
 * Data is read only for a LIVE quarter: a quarter in setup or not set up shows nothing of that setup (BR-06, FR-46).
 * Used by the Plans and the Rules and configs facades; provided once per page.
 */
@Injectable()
export class LiveScopeFacade {
  private readonly api = inject(OfferingApi);
  private readonly requests = new Subject<Partial<QuarterScope>>();

  readonly offerings = signal<Offerings | null>(null);
  readonly scope = signal<QuarterScope | null>(null);

  /** Exchanges with their quarters, in the order of the offering's tiles. */
  readonly exchanges = computed<ExchangeOption[]>(() => {
    const byExchange = new Map<string, string[]>();
    (this.offerings()?.tiles ?? []).forEach((t) => byExchange.set(t.exchange, [...(byExchange.get(t.exchange) ?? []), t.quarter]));
    return [...byExchange].map(([code, quarters]) => ({ code, quarters }));
  });
  readonly years = computed(() => {
    const o = this.offerings();
    return o ? [...new Set([...o.availableYears, o.planYear])].sort((a, b) => a - b) : [];
  });
  readonly tile = computed(() => {
    const s = this.scope();
    return s ? this.offerings()?.tiles.find((t) => t.exchange === s.exchange && t.quarter === s.quarter) ?? null : null;
  });
  readonly status = computed(() => this.tile()?.status ?? null);
  /** Identifies the scope; table filters start over when it changes. */
  readonly key = computed(() => {
    const s = this.scope();
    return s ? `${s.exchange}|${s.quarter}|${s.planYear}` : '';
  });
  readonly activationSetupId = computed(() => this.tile()?.activation?.setupId ?? null);
  /** The scope while its quarter is LIVE, otherwise null; feature data is read for this scope only. */
  readonly liveScope = computed<QuarterScope | null>(() => (this.status() === 'LIVE' ? this.scope() : null), { equal: sameScope });
  /** Why there is no data to show, or null when the quarter is LIVE. */
  readonly blockedMessage = computed<string | null>(() => {
    const s = this.scope();
    if (!s) return this.offerings() ? 'There is no exchange or quarter to show for this plan year.' : null;
    const where = `${s.exchange} ${s.quarter}`;
    switch (this.status()) {
      case 'LIVE': return null;
      case 'IN_SETUP': return `The ${s.planYear} setup for ${where} is in progress. Its data appears here once it is approved and activated.`;
      default: return `No ${s.planYear} plan year for ${where} yet.`;
    }
  });

  constructor() {
    this.requests.pipe(
      switchMap((wanted) => {
        const loaded = this.offerings();
        if (loaded && (wanted.planYear === undefined || wanted.planYear === loaded.planYear)) return of({ offerings: loaded, wanted });
        return this.api.get(wanted.planYear).pipe(map((offerings) => ({ offerings, wanted })), catchError(() => EMPTY));
      }),
      takeUntilDestroyed(),
    ).subscribe(({ offerings, wanted }) => {
      this.offerings.set(offerings);
      this.scope.set(resolve(offerings, wanted));
    });
  }

  /** Shows the wanted scope; missing or unknown parts fall back to the first LIVE quarter of the plan year in effect today. */
  open(wanted: Partial<QuarterScope>) {
    this.requests.next(wanted);
  }
}

function resolve(offerings: Offerings, wanted: Partial<QuarterScope>): QuarterScope | null {
  const tiles = offerings.tiles;
  const tile = tiles.find((t) => t.exchange === wanted.exchange && t.quarter === wanted.quarter)
    ?? tiles.find((t) => t.exchange === wanted.exchange)
    ?? tiles.find((t) => t.status === 'LIVE')
    ?? tiles[0];
  return tile ? { exchange: tile.exchange, quarter: tile.quarter, planYear: offerings.planYear } : null;
}

function sameScope(a: QuarterScope | null, b: QuarterScope | null): boolean {
  return a === b || (!!a && !!b && a.exchange === b.exchange && a.quarter === b.quarter && a.planYear === b.planYear);
}

/** Reads a scope from the page's query parameters. */
export function scopeFromQuery(params: { get(name: string): string | null }): Partial<QuarterScope> {
  const year = Number(params.get('planYear'));
  return {
    exchange: params.get('exchange') ?? undefined,
    quarter: params.get('quarter') ?? undefined,
    planYear: Number.isInteger(year) && year > 0 ? year : undefined,
  };
}
