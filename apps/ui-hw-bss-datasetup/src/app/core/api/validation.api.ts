import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Report, RunDetail, RunSummary, Stage } from '../models';
import { toParams } from './http';
import { URLS } from './url-constants';

/** Validation runs of a setup (/setup/validation/runs). */
@Injectable({ providedIn: 'root' })
export class ValidationApi {
  private readonly http = inject(HttpClient);

  run(setupId: number, stage: Stage, area: string | null) {
    return this.http.post<Report>(URLS.validation.runs, { stage, area: area || null }, { params: toParams({ setupId }) });
  }
  /** Newest first. */
  runs(setupId: number) { return this.http.get<RunSummary[]>(URLS.validation.runs, { params: toParams({ setupId }) }); }
  detail(runId: number) { return this.http.get<RunDetail>(URLS.validation.run(runId)); }
}
