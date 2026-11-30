import { ChangeDetectionStrategy, Component, effect, inject, untracked } from '@angular/core';
import { AuditTable } from '../../shared/audit-table';
import { AuditFacade } from '../audit.facade';
import { SetupFacade } from './setup.facade';

/** FR-36 — everything recorded against this setup. */
@Component({
  selector: 'app-history',
  imports: [AuditTable],
  providers: [AuditFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card">
      <div class="card-head"><h2>History of this setup</h2><span class="small muted">{{ audit.total() }} entries, newest first</span></div>
      <app-audit-table [entries]="audit.entries()" />
      <div class="card-foot">
        <span>Page {{ audit.page() + 1 }} of {{ audit.pages() || 1 }}</span>
        <div class="row">
          <button type="button" class="btn sm" [disabled]="audit.page() === 0" (click)="audit.goTo(audit.page() - 1)">Previous</button>
          <button type="button" class="btn sm" [disabled]="audit.page() + 1 >= audit.pages()" (click)="audit.goTo(audit.page() + 1)">Next</button>
        </div>
      </div>
    </section>
  `,
})
export class History {
  private readonly setup = inject(SetupFacade);
  protected readonly audit = inject(AuditFacade);

  constructor() {
    effect(() => {
      this.setup.version();
      const id = this.setup.id();
      if (id) untracked(() => this.audit.search({ setupId: id }));
    });
  }
}
