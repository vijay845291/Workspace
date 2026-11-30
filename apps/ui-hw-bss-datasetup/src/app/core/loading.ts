import { Injectable, computed, signal } from '@angular/core';

/** Number of user-started requests in flight; fed by loadingInterceptor. */
@Injectable({ providedIn: 'root' })
export class Loading {
  private readonly inFlight = signal(0);
  readonly active = computed(() => this.inFlight() > 0);

  start() { this.inFlight.update((n) => n + 1); }
  stop() { this.inFlight.update((n) => Math.max(0, n - 1)); }
}
