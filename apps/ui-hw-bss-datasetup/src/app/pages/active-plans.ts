import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Crumbs } from '../shared/crumbs';
import { DayPipe } from '../shared/pipes';
import { ActivePlansFacade } from './active-plans.facade';

/** FR-30 — what downstream products see: active plans of a quarter on a date. */
@Component({
  selector: 'app-active-plans',
  imports: [FormsModule, DayPipe, Crumbs],
  providers: [ActivePlansFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="page">
      <div class="stack tight">
        <app-crumbs title="Active plans" />
        <span class="muted">The consumer view: plans of setups in progress never appear here until the setup is activated.</span>
      </div>
      <section class="card">
        <div class="card-bar">
          <label class="field" style="width: 140px"><span class="sr-only">Quarter</span>
            <select class="select" [(ngModel)]="quarter" (ngModelChange)="load()">
              @for (q of facade.quarters(); track q) { <option [value]="q">{{ q }}</option> }
            </select>
          </label>
          <label class="field" style="width: 180px"><span class="sr-only">As of</span>
            <input class="input" type="date" [(ngModel)]="asOf" (change)="load()">
          </label>
          <span class="spacer"></span>
          <span class="small muted">{{ facade.total() }} active plan{{ facade.total() === 1 ? '' : 's' }}</span>
        </div>
        <div class="table-wrap">
          <table class="data">
            <thead><tr><th>Plan ID</th><th>Name</th><th>Type</th><th>Carrier</th><th>Situs</th><th>Category</th><th>Effective</th><th>Ends</th></tr></thead>
            <tbody>
              @for (p of facade.plans(); track p.code) {
                <tr>
                  <td class="strong">{{ p.code }}</td><td>{{ p.name }}</td><td>{{ p.benefitType.name || p.benefitType.code }}</td><td>{{ p.carrier?.name || '—' }}</td>
                  <td>{{ p.situs }}</td><td>{{ p.category || '—' }}</td><td>{{ p.effectiveFrom | day }}</td><td>{{ p.effectiveTo ? (p.effectiveTo | day) : 'Open-ended' }}</td>
                </tr>
              } @empty { <tr><td colspan="8" class="empty">No active plans for this quarter on this date.</td></tr> }
            </tbody>
          </table>
        </div>
      </section>
    </main>
  `,
})
export class ActivePlans {
  protected readonly facade = inject(ActivePlansFacade);
  protected quarter = 'Q1';
  protected asOf = new Date().toISOString().slice(0, 10);

  constructor() {
    this.load();
  }

  protected load() { this.facade.load(this.quarter, this.asOf); }
}
