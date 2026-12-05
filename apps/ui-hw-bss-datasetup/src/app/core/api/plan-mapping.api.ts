import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { map } from 'rxjs';
import { PlanMappingChange, PlanMappingClassification, PlanMappingList, PlanMappingRow, UploadResult } from '../models';
import { MAX_PAGE, allPages, csvForm, toParams } from './http';
import { URLS } from './url-constants';

/** Phase 03 (/setup/plan-mapping): the plans of a setup in one list, whatever their classification (FR-10 to FR-13). */
@Injectable({ providedIn: 'root' })
export class PlanMappingApi {
  private readonly http = inject(HttpClient);

  /** One page of plans with the counts of every classification. */
  list(setupId: number, filter: { classification?: PlanMappingClassification; withoutCarrier?: boolean } = {}, page = 0, size = 50) {
    return this.http.get<PlanMappingList>(URLS.planMapping.root, { params: toParams({ setupId, ...filter, page, size }) });
  }
  /** Every plan of the setup, page by page. */
  all(setupId: number) {
    return allPages((page) => this.list(setupId, {}, page, MAX_PAGE));
  }
  /** The counts of every classification, read with the smallest page. */
  counts(setupId: number) {
    return this.list(setupId, {}, 0, 1).pipe(map((l) => l.counts));
  }
  /** One plan of any classification, with its name history. */
  get(setupId: number, code: string) {
    return this.http.get<PlanMappingRow>(URLS.planMapping.plan(code), { params: toParams({ setupId }) });
  }

  /** Only the fields sent change; they must fit the plan's classification. */
  change(setupId: number, code: string, body: PlanMappingChange) {
    return this.http.patch<PlanMappingRow>(URLS.planMapping.plan(code), body, { params: toParams({ setupId }) });
  }
  /** The same change for several plans: carrier and/or base plan for new plans, or one going-away action. All or none. */
  changeMany(setupId: number, planCodes: string[], changes: PlanMappingChange) {
    return this.http.patch<PlanMappingRow[]>(URLS.planMapping.root, { planCodes, changes }, { params: toParams({ setupId }) });
  }
  /** Base plan corrections from a CSV file; one result per row. */
  importBasePlans(setupId: number, file: File) {
    return this.http.post<UploadResult>(URLS.planMapping.basePlansImport, csvForm(file), { params: toParams({ setupId }) });
  }
}
