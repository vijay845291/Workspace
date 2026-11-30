import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Offerings } from '../models';
import { toParams } from './http';
import { URLS } from './url-constants';

/** /setup/offering: one tile per exchange and quarter for a plan year (FR-46). */
@Injectable({ providedIn: 'root' })
export class OfferingApi {
  private readonly http = inject(HttpClient);

  /** Without a plan year the service answers for the default plan year. */
  get(planYear?: number | null) { return this.http.get<Offerings>(URLS.offering.root, { params: toParams({ planYear }) }); }
}
