import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { background, silent } from '../http-context';
import { LoadSummary, Page, Phase, PhaseChange, Report, RequestStatus, Setup, SetupReports, TransitionRequest } from '../models';
import { toParams } from './http';
import { URLS } from './url-constants';

export interface SetupFilter { exchange?: string; quarter?: string; planYear?: number | null; status?: RequestStatus | ''; page?: number; size?: number; sort?: string; }
export interface NewSetup { exchange: string; quarter: string; planYear: number; planYearStart: string; }

/** Reports that may not exist yet (404 until they have run); the caller handles their absence quietly. */
const OPTIONAL_REPORTS: ReadonlySet<keyof SetupReports> = new Set(['validation', 'reconciliation', 'cancellation']);

/** Setups and their workflow (/setup), the phase checks (/setup/validation/checks) and the reports (/setup/reports). */
@Injectable({ providedIn: 'root' })
export class SetupApi {
  private readonly http = inject(HttpClient);

  list(filter: SetupFilter) {
    return this.http.get<Page<Setup>>(URLS.setup.root, { params: toParams({ sort: 'createdAt,desc', ...filter }) });
  }
  create(body: NewSetup) { return this.http.post<Setup>(URLS.setup.root, body); }
  get(setupId: number, polling = false) {
    return this.http.get<Setup>(URLS.setup.byId(setupId), polling ? { context: background() } : {});
  }
  loadSummary(setupId: number) { return this.http.get<LoadSummary>(URLS.setup.loadSummary(setupId)); }
  phaseHistory(setupId: number) { return this.http.get<PhaseChange[]>(URLS.setup.phaseHistory(setupId)); }

  /** Every workflow state change; APPROVE and RETRY answer 202 with the setup. */
  transition(setupId: number, body: TransitionRequest) { return this.http.post<Setup>(URLS.setup.transitions(setupId), body); }

  report<K extends keyof SetupReports>(setupId: number, kind: K) {
    return this.http.get<SetupReports[K]>(URLS.reports(kind), {
      params: toParams({ setupId }),
      ...(OPTIONAL_REPORTS.has(kind) ? { context: silent() } : {}),
    });
  }

  /** The checks of one phase, run now and not stored; P03 includes the Phase 02 rules (blocker panel, FR-21). */
  checks(setupId: number, phase: Phase) {
    return this.http.get<Report>(URLS.validation.checks, { params: toParams({ setupId, phase }), context: background() });
  }
}
