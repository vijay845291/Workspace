import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { RenewalWindow } from '../models';
import { URLS } from './url-constants';

export type NewRenewalWindow = Omit<RenewalWindow, 'id' | 'state'>;

/** /setup/windows: renewal windows (FR-01). */
@Injectable({ providedIn: 'root' })
export class RenewalWindowApi {
  private readonly http = inject(HttpClient);

  list() { return this.http.get<RenewalWindow[]>(URLS.windows.root); }
  create(body: NewRenewalWindow) { return this.http.post<RenewalWindow>(URLS.windows.root, body); }
  changeDates(windowId: number, body: { openDate: string; closeDate: string }) {
    return this.http.patch<RenewalWindow>(URLS.windows.byId(windowId), body);
  }
}
