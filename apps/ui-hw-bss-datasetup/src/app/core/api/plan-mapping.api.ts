import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import {
  BaseMappingBulkChange, ContinuingPlan, Decision, GoingAwayPlan, NewPlan, Page, PlanChange, PlanMappingSummary, UploadResult,
} from '../models';
import { MAX_PAGE, allPages, csvForm, toParams } from './http';
import { URLS } from './url-constants';

/** Phase 03 (/setup/plan-mapping): new, continuing and going-away plans of a setup (FR-10 to FR-13). */
@Injectable({ providedIn: 'root' })
export class PlanMappingApi {
  private readonly http = inject(HttpClient);

  summary(setupId: number) { return this.http.get<PlanMappingSummary>(URLS.planMapping.summary, { params: toParams({ setupId }) }); }

  /** Every new plan of the setup, page by page. */
  allNew(setupId: number) {
    return allPages((page) => this.http.get<Page<NewPlan>>(URLS.planMapping.newPlans, { params: toParams({ setupId, page, size: MAX_PAGE }) }));
  }
  /** Every continuing plan of the setup, page by page. */
  allContinuing(setupId: number) {
    return allPages((page) => this.http.get<Page<ContinuingPlan>>(URLS.planMapping.continuing, { params: toParams({ setupId, page, size: MAX_PAGE }) }));
  }
  /** The whole going-away list. */
  allGoingAway(setupId: number) {
    return allPages((page) => this.http.get<Page<GoingAwayPlan>>(URLS.planMapping.goingAway, { params: toParams({ setupId, page, size: MAX_PAGE }) }));
  }

  changeNew(setupId: number, code: string, body: PlanChange) {
    return this.http.patch<NewPlan>(URLS.planMapping.newPlan(code), body, { params: toParams({ setupId }) });
  }
  /** The same carrier and/or base plan for several new plans; all change or none. */
  changeManyNew(setupId: number, planCodes: string[], change: { offeringCarrierId?: number; baseMapping?: BaseMappingBulkChange }) {
    return this.http.patch<NewPlan[]>(URLS.planMapping.newPlans, { planCodes, ...change }, { params: toParams({ setupId }) });
  }
  /** Base plan corrections from a CSV file; one result per row. */
  importBasePlans(setupId: number, file: File) {
    return this.http.post<UploadResult>(URLS.planMapping.basePlansImport, csvForm(file), { params: toParams({ setupId }) });
  }

  /** The name a continuing plan takes from the new plan year; its current name removes the rename. */
  rename(setupId: number, code: string, newName: string) {
    return this.http.patch<ContinuingPlan>(URLS.planMapping.continuingPlan(code), { newName }, { params: toParams({ setupId }) });
  }

  /** Ends continuing plans by hand; they join the going-away list as CONFIRMED. */
  endPlans(setupId: number, planCodes: string[], reason: string) {
    return this.http.post<GoingAwayPlan[]>(URLS.planMapping.goingAway, { planCodes, reason }, { params: toParams({ setupId }) });
  }
  /** One decision for several entries of the going-away list; all change or none. */
  decideMany(setupId: number, planCodes: string[], decision: Decision, reason: string | null) {
    return this.http.patch<GoingAwayPlan[]>(URLS.planMapping.goingAway, { planCodes, decision, reason }, { params: toParams({ setupId }) });
  }
  decide(setupId: number, code: string, decision: Decision, reason: string | null) {
    return this.http.put<GoingAwayPlan>(URLS.planMapping.goingAwayPlan(code), { decision, reason }, { params: toParams({ setupId }) });
  }
  /** Takes a plan ended by hand off the list again. */
  removeGoingAway(setupId: number, code: string) {
    return this.http.delete<void>(URLS.planMapping.goingAwayPlan(code), { params: toParams({ setupId }) });
  }
}
