import { Injectable, computed, inject, signal } from '@angular/core';
import { OfferingApi } from '../core/api/offering.api';
import { RenewalWindowApi } from '../core/api/renewal-window.api';
import { SetupFilter, SetupApi } from '../core/api/setup.api';
import { calls } from '../core/calls';
import { RenewalWindow, RequestStatus, Setup } from '../core/models';
import { Toasts } from '../core/toast';

const LIST_SIZE = 100;
const IN_PROGRESS: RequestStatus[] = ['PENDING', 'IN_PROGRESS', 'MAPPING', 'CONFIGURING', 'RETURNED'];

export interface StatusTile { label: string; value: number; color: string; }

/** Setup list: filter setups and create one while its renewal window is open (FR-02, FR-03). */
@Injectable()
export class SetupListFacade {
  private readonly setupApi = inject(SetupApi);
  private readonly windowApi = inject(RenewalWindowApi);
  private readonly offeringApi = inject(OfferingApi);
  private readonly toasts = inject(Toasts);
  private readonly call = calls();

  readonly setups = signal<Setup[]>([]);
  readonly total = signal(0);
  readonly windows = signal<RenewalWindow[]>([]);
  /** Exchange codes, from the offering tiles. */
  readonly exchanges = signal<string[]>([]);
  readonly creating = signal(false);
  /** FR-02: a setup can be created only while its window is open. */
  readonly openWindows = computed(() => this.windows().filter((w) => w.state === 'OPEN'));

  readonly tiles = computed<StatusTile[]>(() => {
    const counts = new Map<RequestStatus, number>();
    this.setups().forEach((s) => counts.set(s.status, (counts.get(s.status) ?? 0) + 1));
    const count = (...statuses: RequestStatus[]) => statuses.reduce((sum, s) => sum + (counts.get(s) ?? 0), 0);
    return [
      { label: 'In progress', value: count(...IN_PROGRESS), color: '#8A6BD1' },
      { label: 'Awaiting approval', value: count('AWAITING_APPROVAL'), color: '#D9A441' },
      { label: 'Completed', value: count('COMPLETED'), color: '#4FA77A' },
      { label: 'Failed', value: count('FAILED'), color: '#D2727A' },
    ];
  });

  constructor() {
    this.call(this.windowApi.list(), (w) => this.windows.set(w));
    this.call(this.offeringApi.get(), (o) => this.exchanges.set([...new Set(o.tiles.map((t) => t.exchange))]));
  }

  load(filter: Omit<SetupFilter, 'size'>) {
    this.call(this.setupApi.list({ ...filter, size: LIST_SIZE }), (p) => {
      this.setups.set(p.content);
      this.total.set(p.page.totalElements);
    });
  }

  /** The default first day of the plan year for a window: 1 January of its plan year. */
  defaultStartDate(windowId: number | null): string {
    const w = this.windows().find((x) => x.id === windowId);
    return w ? `${w.planYear}-01-01` : '';
  }

  create(windowId: number, planYearStart: string, then: (setup: Setup) => void) {
    const w = this.windows().find((x) => x.id === windowId);
    if (!w) return;
    this.creating.set(true);
    this.call(this.setupApi.create({ exchange: w.exchange, quarter: w.quarter, planYear: w.planYear, planYearStart }), (s) => {
      this.creating.set(false);
      this.toasts.success(`Setup #${s.id} created`, 'BPL data will be loaded automatically.');
      then(s);
    }, () => this.creating.set(false));
  }
}
