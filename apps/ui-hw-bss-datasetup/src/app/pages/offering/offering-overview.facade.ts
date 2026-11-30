import { Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subject, catchError, of, switchMap } from 'rxjs';
import { OfferingApi } from '../../core/api/offering.api';
import { Offerings } from '../../core/models';

/** Offering overview (FR-46): one tile per exchange and quarter for a chosen plan year. */
@Injectable()
export class OfferingOverviewFacade {
  private readonly api = inject(OfferingApi);
  private readonly years$ = new Subject<number | null>();

  readonly offerings = signal<Offerings | null>(null);
  readonly years = computed(() => {
    const o = this.offerings();
    return o ? [...new Set([...o.availableYears, o.planYear])].sort((a, b) => a - b) : [];
  });

  constructor() {
    this.years$.pipe(
      switchMap((year) => this.api.get(year).pipe(catchError(() => of(null)))),
      takeUntilDestroyed(),
    ).subscribe((o) => this.offerings.set(o));
  }

  /** Null: the plan year in effect today. */
  show(planYear: number | null) {
    this.years$.next(planYear);
  }
}
