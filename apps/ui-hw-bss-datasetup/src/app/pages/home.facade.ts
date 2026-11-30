import { Injectable, computed, inject, signal } from '@angular/core';
import { CarrierApi } from '../core/api/carrier.api';
import { OfferingApi } from '../core/api/offering.api';
import { RenewalWindowApi } from '../core/api/renewal-window.api';
import { SetupApi } from '../core/api/setup.api';
import { calls } from '../core/calls';
import { Offerings, RenewalWindow, RequestStatus, Setup } from '../core/models';

/** Setups still being worked on (the same statuses the setup list counts as in progress). */
const IN_PROGRESS: ReadonlySet<RequestStatus> = new Set(['PENDING', 'IN_PROGRESS', 'MAPPING', 'CONFIGURING', 'RETURNED']);
/** The contract's largest setup page; enough to count the open setups. */
const SETUP_PAGE = 200;

/** Home page: area tiles with a one-line stat each. */
@Injectable()
export class HomeFacade {
  private readonly offeringApi = inject(OfferingApi);
  private readonly setupApi = inject(SetupApi);
  private readonly windowApi = inject(RenewalWindowApi);
  private readonly carrierApi = inject(CarrierApi);
  private readonly call = calls();

  /** The plan year in effect today, with its quarter tiles. */
  readonly offerings = signal<Offerings | null>(null);
  private readonly setups = signal<Setup[] | null>(null);
  private readonly windows = signal<RenewalWindow[] | null>(null);
  readonly carrierCount = signal<number | null>(null);

  readonly quarters = computed(() => {
    const tiles = this.offerings()?.tiles;
    if (!tiles) return null;
    const count = (status: string) => tiles.filter((t) => t.status === status).length;
    return {
      total: tiles.length,
      live: count('LIVE'),
      inSetup: count('IN_SETUP'),
    };
  });
  readonly setupCounts = computed(() => {
    const setups = this.setups();
    if (!setups) return null;
    return {
      inProgress: setups.filter((s) => IN_PROGRESS.has(s.status)).length,
      awaitingApproval: setups.filter((s) => s.status === 'AWAITING_APPROVAL').length,
    };
  });
  readonly openWindows = computed(() => this.windows()?.filter((w) => w.state === 'OPEN').length ?? null);

  constructor() {
    this.call(this.offeringApi.get(), (o) => this.offerings.set(o));
    this.call(this.setupApi.list({ size: SETUP_PAGE }), (p) => this.setups.set(p.content));
    this.call(this.windowApi.list(), (w) => this.windows.set(w));
    this.call(this.carrierApi.list(), (c) => this.carrierCount.set(c.length));
  }
}
