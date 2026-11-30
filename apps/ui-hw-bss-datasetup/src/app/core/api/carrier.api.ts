import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { silent } from '../http-context';
import { Availability, CarrierMapping, DataScope, OfferingCarrier, UploadResult } from '../models';
import { csvForm, toParams } from './http';
import { URLS } from './url-constants';

export interface NewCarrier { name: string; bplCarrier: string; exclMedPlan: string | null; }
export type CarrierChange = Partial<{ name: string; bplCarrier: string; exclMedPlan: string }>;
export interface NewAvailability { postalCode: string; county: string; stateCode: string; }

/** Phase 02 (/setup/carrier, /setup/carrier-mapping): offering carriers, their availability and the BPL carrier mapping. */
@Injectable({ providedIn: 'root' })
export class CarrierApi {
  private readonly http = inject(HttpClient);

  /** With a scope, each carrier carries its plan count in that scope. */
  list(scope?: DataScope, bplCarrier?: string) {
    return this.http.get<OfferingCarrier[]>(URLS.carrier.root, { params: toParams({ ...scope, bplCarrier }) });
  }
  get(carrierId: number, setupId?: number) {
    return this.http.get<OfferingCarrier>(URLS.carrier.byId(carrierId), { params: toParams({ setupId }) });
  }
  create(setupId: number, body: NewCarrier) { return this.http.post<OfferingCarrier>(URLS.carrier.root, body, { params: toParams({ setupId }) }); }
  change(setupId: number, carrierId: number, body: CarrierChange) {
    return this.http.patch<OfferingCarrier>(URLS.carrier.byId(carrierId), body, { params: toParams({ setupId }) });
  }
  /**
   * Removes an offering carrier that nothing refers to (DD-9). A 409 carrier-in-use lists the references per table;
   * the caller shows it, so the request is silent.
   */
  remove(setupId: number, carrierId: number) {
    return this.http.delete<void>(URLS.carrier.byId(carrierId), { params: toParams({ setupId }), context: silent() });
  }

  /** ZIP and county rows on the setup's plan-year start date; without a setup on asOf (default today). */
  availability(carrierId: number, setupId?: number, asOf?: string) {
    return this.http.get<Availability[]>(URLS.carrier.availability(carrierId), { params: toParams({ setupId, asOf }) });
  }
  addAvailability(setupId: number, carrierId: number, body: NewAvailability) {
    return this.http.post<Availability>(URLS.carrier.availability(carrierId), body, { params: toParams({ setupId }) });
  }
  removeAvailability(setupId: number, carrierId: number, rowId: number) {
    return this.http.delete<void>(URLS.carrier.availabilityRow(carrierId, rowId), { params: toParams({ setupId }) });
  }
  importAvailability(setupId: number, file: File) {
    return this.http.post<UploadResult>(URLS.carrier.availabilityImport, csvForm(file), { params: toParams({ setupId }) });
  }

  /** Each BPL carrier of the setup with its new plans and offering carriers (FR-08). */
  mapping(setupId: number) { return this.http.get<CarrierMapping[]>(URLS.carrierMapping.root, { params: toParams({ setupId }) }); }
}
