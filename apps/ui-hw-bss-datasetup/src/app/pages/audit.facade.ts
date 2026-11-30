import { Injectable, inject, signal } from '@angular/core';
import { AuditApi, AuditFilter } from '../core/api/audit.api';
import { calls } from '../core/calls';
import { AuditEntry } from '../core/models';

const PAGE_SIZE = 25;

/** One page of audit entries for a filter (FR-36); used by the audit log and a setup's history tab. */
@Injectable()
export class AuditFacade {
  private readonly api = inject(AuditApi);
  private readonly call = calls();
  private filter: AuditFilter = {};

  readonly entries = signal<AuditEntry[]>([]);
  readonly total = signal(0);
  readonly page = signal(0);
  readonly pages = signal(0);

  search(filter: AuditFilter) {
    this.filter = filter;
    this.goTo(0);
  }

  goTo(page: number) {
    this.call(this.api.search({ ...this.filter, page, size: PAGE_SIZE }), (p) => {
      this.entries.set(p.content);
      this.total.set(p.page.totalElements);
      this.page.set(p.page.number);
      this.pages.set(p.page.totalPages);
    });
  }
}
