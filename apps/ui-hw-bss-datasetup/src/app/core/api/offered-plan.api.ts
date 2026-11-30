import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { OfferedPlan, Page, QuarterScope } from '../models';
import { MAX_PAGE, allPages, toParams } from './http';
import { URLS } from './url-constants';

/** Read-only plans: a live quarter (/setup/live-plans) and the active plans of a quarter on a date (/setup/active-plans). */
@Injectable({ providedIn: 'root' })
export class OfferedPlanApi {
  private readonly http = inject(HttpClient);

  /** Every plan of a live quarter, page by page; 404 unless the quarter is LIVE. */
  live(scope: QuarterScope) {
    return allPages((page) => this.http.get<Page<OfferedPlan>>(URLS.livePlans.root, { params: toParams({ ...scope, page, size: MAX_PAGE }) }));
  }
  /** Every active plan of a quarter on a date, as downstream services read them. */
  active(quarter: string, asOf: string) {
    return allPages((page) => this.http.get<Page<OfferedPlan>>(URLS.activePlans.root, { params: toParams({ quarter, asOf, page, size: MAX_PAGE }) }));
  }
}
