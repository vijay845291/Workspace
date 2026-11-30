import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { AuditEntry, Page } from '../models';
import { toParams } from './http';
import { URLS } from './url-constants';

export interface AuditFilter { setupId?: number | null; table?: string; actor?: string; action?: string; page?: number; size?: number; }

/** /setup/audit: the audit log (FR-36). */
@Injectable({ providedIn: 'root' })
export class AuditApi {
  private readonly http = inject(HttpClient);

  search(filter: AuditFilter) { return this.http.get<Page<AuditEntry>>(URLS.audit.root, { params: toParams({ ...filter }) }); }
}
