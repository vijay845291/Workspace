import { Injectable, computed, inject, signal } from '@angular/core';
import { OfferedPlanApi } from '../core/api/offered-plan.api';
import { OfferingApi } from '../core/api/offering.api';
import { calls } from '../core/calls';
import { OfferedPlan } from '../core/models';

/** The consumer view: active plans of a quarter on a date, as downstream services read them (FR-30). */
@Injectable()
export class ActivePlansFacade {
  private readonly planApi = inject(OfferedPlanApi);
  private readonly offeringApi = inject(OfferingApi);
  private readonly call = calls();

  /** OE quarters of every exchange, from the offering tiles. */
  readonly quarters = signal<string[]>([]);
  /** Every active plan of the quarter on the date (all pages). */
  readonly plans = signal<OfferedPlan[]>([]);
  readonly total = computed(() => this.plans().length);

  constructor() {
    this.call(this.offeringApi.get(), (o) => this.quarters.set(o.tiles.map((t) => t.quarter)));
  }

  load(quarter: string, asOf: string) {
    this.call(this.planApi.active(quarter, asOf), (p) => this.plans.set(p));
  }
}
