import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Crumbs } from '../shared/crumbs';
import { AuditTable } from '../shared/audit-table';
import { AuditFacade } from './audit.facade';

/** FR-36 — search the history of any setup or record. */
@Component({
  selector: 'app-audit-log',
  imports: [FormsModule, AuditTable, Crumbs],
  providers: [AuditFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="page">
      <div class="stack tight">
        <app-crumbs title="Audit log" />
        <span class="muted">Every change, decision, upload and status change with who, when, and the old and new values.</span>
      </div>
      <section class="card">
        <div class="card-bar">
          <input class="input" style="width: 140px" type="number" placeholder="Setup #" aria-label="Setup number" [(ngModel)]="setupId" (change)="search()">
          <input class="input" style="width: 220px" placeholder="Table, e.g. bundle_plan" aria-label="Table" [(ngModel)]="table" (change)="search()">
          <input class="input" style="width: 150px" placeholder="User ID" aria-label="User" [(ngModel)]="actor" (change)="search()">
          <select class="select" style="width: 150px" aria-label="Action" [(ngModel)]="action" (ngModelChange)="search()">
            <option value="">All actions</option>
            @for (a of actions; track a) { <option [value]="a">{{ a }}</option> }
          </select>
          <span class="spacer"></span>
          <span class="small muted">{{ audit.total() }} entries</span>
        </div>
        <app-audit-table [entries]="audit.entries()" [showSetup]="true" />
        <div class="card-foot">
          <span>Page {{ audit.page() + 1 }} of {{ audit.pages() || 1 }}</span>
          <div class="row">
            <button type="button" class="btn sm" [disabled]="audit.page() === 0" (click)="audit.goTo(audit.page() - 1)">Previous</button>
            <button type="button" class="btn sm" [disabled]="audit.page() + 1 >= audit.pages()" (click)="audit.goTo(audit.page() + 1)">Next</button>
          </div>
        </div>
      </section>
    </main>
  `,
})
export class AuditLog {
  protected readonly audit = inject(AuditFacade);
  protected readonly actions = ['CREATE', 'UPDATE', 'DELETE', 'STATUS', 'PHASE', 'UPLOAD'];
  protected setupId: number | null = null;
  protected table = '';
  protected actor = '';
  protected action = '';

  constructor() {
    this.search();
  }

  protected search() {
    this.audit.search({ setupId: this.setupId, table: this.table.trim(), actor: this.actor.trim(), action: this.action });
  }
}
