import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { CarrierApi } from '../../core/api/carrier.api';
import { SetupApi } from '../../core/api/setup.api';
import { calls } from '../../core/calls';
import { OfferingCarrier, Preview } from '../../core/models';
import { SetupFacade } from './setup.facade';

/** Review tab: the preview and comparisons the reviewer decides on (FR-25..27). Approve and return are setup actions. */
@Injectable()
export class ReviewFacade {
  private readonly setupApi = inject(SetupApi);
  private readonly carrierApi = inject(CarrierApi);
  private readonly setup = inject(SetupFacade);
  private readonly call = calls();

  readonly preview = signal<Preview | null>(null);
  private readonly carriers = signal<OfferingCarrier[]>([]);
  private readonly carrierNames = computed(() => new Map(this.carriers().map((c) => [c.id, c.name])));

  constructor() {
    effect(() => {
      this.setup.version();
      const id = this.setup.id();
      const loaded = !!this.setup.setup()?.bplPulledAt;
      if (id && loaded) untracked(() => this.load(id));
    });
  }

  carrierName(id: number | null | undefined) {
    return id ? this.carrierNames().get(id) ?? `#${id}` : '—';
  }

  private load(id: number) {
    this.call(this.setupApi.report(id, 'preview'), (p) => this.preview.set(p));
    this.call(this.carrierApi.list({ setupId: id }), (c) => this.carriers.set(c));
  }
}
