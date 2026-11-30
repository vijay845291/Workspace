import { Injectable, computed, inject, signal } from '@angular/core';
import { CarrierApi } from '../core/api/carrier.api';
import { calls } from '../core/calls';
import { Availability, OfferingCarrier } from '../core/models';

/** Offering carriers with name history and availability on a date (read view). */
@Injectable()
export class CarriersFacade {
  private readonly api = inject(CarrierApi);
  private readonly call = calls();

  readonly carriers = signal<OfferingCarrier[]>([]);
  readonly selected = signal<OfferingCarrier | null>(null);
  readonly availability = signal<Availability[]>([]);
  readonly query = signal('');
  readonly asOf = signal(new Date().toISOString().slice(0, 10));
  readonly filtered = computed(() => {
    const q = this.query().toLowerCase();
    return this.carriers().filter((c) => !q || c.name.toLowerCase().includes(q) || c.bplCarrier.toLowerCase().includes(q));
  });

  constructor() {
    this.call(this.api.list(), (c) => this.carriers.set(c));
  }

  select(carrier: OfferingCarrier) {
    this.selected.set(carrier);
    this.loadAvailability();
  }

  showAsOf(date: string) {
    this.asOf.set(date);
    this.loadAvailability();
  }

  private loadAvailability() {
    const c = this.selected();
    if (c) this.call(this.api.availability(c.id, undefined, this.asOf()), (rows) => this.availability.set(rows));
  }
}
