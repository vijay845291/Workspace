import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Crumbs } from '../shared/crumbs';
import { DayPipe } from '../shared/pipes';
import { CarriersFacade } from './carriers.facade';

/** Offering carriers with name history and availability (read view; changes are made inside a setup's Phase 02, Benefit types and carriers). */
@Component({
  selector: 'app-carriers',
  imports: [FormsModule, DayPipe, Crumbs],
  providers: [CarriersFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="page">
      <div class="stack tight">
        <app-crumbs title="Offering carriers" />
        <span class="muted">Region-level carriers and the BPL carrier each maps to. Add or rename carriers in a setup’s Phase 02, Benefit types and carriers.</span>
      </div>
      <div class="split">
        <section class="card main">
          <div class="card-bar">
            <label class="field" style="width: 280px"><span class="sr-only">Search</span>
              <input class="input" type="search" placeholder="Search carrier or BPL carrier" [ngModel]="facade.query()" (ngModelChange)="facade.query.set($event)">
            </label>
          </div>
          <div class="table-wrap">
            <table class="data">
              <thead><tr><th>Offering carrier</th><th>BPL carrier</th><th>Excl. med plan</th><th>Name history</th></tr></thead>
              <tbody>
                @for (c of facade.filtered(); track c.id) {
                  <tr [class.selected]="facade.selected()?.id === c.id" style="cursor: pointer" (click)="facade.select(c)">
                    <td><button type="button" class="btn link strong" (click)="facade.select(c)">{{ c.name }}</button><span class="sub">#{{ c.id }}</span></td>
                    <td>{{ c.bplCarrier }}</td>
                    <td>{{ c.exclMedPlan || '—' }}</td>
                    <td>@for (n of c.nameHistory ?? []; track n.effectiveDate) { <span class="sub">{{ n.name }} · {{ n.effectiveDate | day }} → {{ n.endDate | day }}</span> }</td>
                  </tr>
                } @empty { <tr><td colspan="4" class="empty">No carriers found.</td></tr> }
              </tbody>
            </table>
          </div>
        </section>
        <aside class="side">
          <section class="card pad">
            @if (facade.selected(); as c) {
              <h2>{{ c.name }} availability</h2>
              <label class="field"><span>As of</span><input #asOf class="input" type="date" [value]="facade.asOf()" (change)="facade.showAsOf(asOf.value)"></label>
              <ul class="stack" style="list-style: none; margin: 0; padding: 0">
                @for (a of facade.availability(); track a.id) {
                  <li class="inset row between"><span class="strong">{{ a.stateCode }}{{ a.postalCode ? ' · ' + a.postalCode : '' }}</span><span class="small muted">{{ a.county || 'All counties' }} · from {{ a.effectiveDate | day }}</span></li>
                } @empty { <li class="muted small">No availability rows on this date.</li> }
              </ul>
            } @else {
              <h2>Availability</h2><span class="muted">Choose a carrier to see where it is available.</span>
            }
          </section>
        </aside>
      </div>
    </main>
  `,
})
export class Carriers {
  protected readonly facade = inject(CarriersFacade);
}
