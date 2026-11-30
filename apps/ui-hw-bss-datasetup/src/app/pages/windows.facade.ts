import { Injectable, computed, inject, signal } from '@angular/core';
import { OfferingApi } from '../core/api/offering.api';
import { NewRenewalWindow, RenewalWindowApi } from '../core/api/renewal-window.api';
import { calls } from '../core/calls';
import { OfferingTile, RenewalWindow } from '../core/models';
import { Toasts } from '../core/toast';

/** Renewal windows (FR-01); Admins create windows and change their dates. */
@Injectable()
export class WindowsFacade {
  private readonly api = inject(RenewalWindowApi);
  private readonly offeringApi = inject(OfferingApi);
  private readonly toasts = inject(Toasts);
  private readonly call = calls();

  readonly windows = signal<RenewalWindow[]>([]);
  /** Exchanges and their OE quarters, from the offering tiles. */
  private readonly tiles = signal<OfferingTile[]>([]);
  readonly exchanges = computed(() => {
    const byExchange = new Map<string, string[]>();
    this.tiles().forEach((t) => byExchange.set(t.exchange, [...(byExchange.get(t.exchange) ?? []), t.quarter]));
    return [...byExchange].map(([code, quarters]) => ({ code, quarters }));
  });

  constructor() {
    this.load();
    this.call(this.offeringApi.get(), (o) => this.tiles.set(o.tiles));
  }

  quartersOf(exchange: string): string[] {
    return this.exchanges().find((e) => e.code === exchange)?.quarters ?? [];
  }

  create(body: NewRenewalWindow, then: () => void) {
    this.call(this.api.create(body), () => this.saved('Renewal window created', then));
  }

  changeDates(id: number, openDate: string, closeDate: string, then: () => void) {
    this.call(this.api.changeDates(id, { openDate, closeDate }), () => this.saved('Window dates changed', then));
  }

  private saved(title: string, then: () => void) {
    this.toasts.success(title);
    then();
    this.load();
  }

  private load() {
    this.call(this.api.list(), (w) => this.windows.set(w));
  }
}
