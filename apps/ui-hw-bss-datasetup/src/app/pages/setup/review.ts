import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { phaseName } from '../../core/labels';
import { UserPhase } from '../../core/models';
import { AuditTable } from '../../shared/audit-table';
import { CheckList } from '../../shared/check-list';
import { Confirmations } from '../../shared/confirm';
import { Modal } from '../../shared/modal';
import { DayPipe } from '../../shared/pipes';
import { ReviewFacade } from './review.facade';
import { SetupFacade } from './setup.facade';

/** Phase 05 — preview, comparisons and the reviewer’s decision (FR-25..27). */
@Component({
  selector: 'app-review',
  imports: [FormsModule, Modal, AuditTable, CheckList, DayPipe],
  providers: [ReviewFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (facade.preview(); as p) {
      @if (setup.canApprove()) {
        <section class="card pad" style="background: var(--accent-tint); border-color: var(--accent-soft-line)">
          <div class="row between">
            <div class="stack tight">
              <h2>Ready for your decision</h2>
              <span class="small muted">Approving checks that BPL is unchanged and activates every plan of this setup together. You cannot approve a setup you created.</span>
            </div>
            <div class="row">
              <button type="button" class="btn" (click)="returning.set({ phase: 'P04', reason: '' })">Return…</button>
              <button type="button" class="btn primary" [disabled]="setup.busy() || setup.isCreator()" (click)="approve()">Approve</button>
            </div>
          </div>
          @if (setup.isCreator()) { <div class="notice warn">You created this setup, so another CDM or Business user must approve it.</div> }
        </section>
      } @else if (setup.status() !== 'AWAITING_APPROVAL') {
        <div class="notice info">This preview reflects the setup as it stands now. It becomes the approval evidence when Phase 04 is completed.</div>
      }

      @if (p.goingAwayShare; as g) {
        @if (g.result === 'WARN') { <div class="notice warn"><strong>Going-away share is high:</strong> {{ g.actual }} of active plans (limit {{ g.expected }}). Confirm with BPL before approving.</div> }
      }

      <div class="grid-tiles">
        <div class="tile"><span class="label"><span class="dot" style="background: #5B8FD6"></span>New</span><span class="value">{{ p.counts.NEW }}</span></div>
        <div class="tile"><span class="label"><span class="dot" style="background: #9AA3AE"></span>Continuing</span><span class="value">{{ p.counts.CONTINUING }}</span></div>
        <div class="tile"><span class="label"><span class="dot" style="background: #8A6BD1"></span>Renamed</span><span class="value">{{ p.counts.CONTINUING_RENAMED }}</span></div>
        <div class="tile"><span class="label"><span class="dot" style="background: #D9A441"></span>Going away</span><span class="value">{{ p.counts.GOING_AWAY }}</span></div>
        <div class="tile"><span class="label"><span class="dot" style="background: #2B7A72"></span>Config changes</span><span class="value">{{ p.configurationChanges.length }}</span></div>
      </div>

      <div class="split">
        <div class="main">
          <section class="card">
            <div class="card-head"><h2>New plans</h2><span class="small muted">Become active together at activation</span></div>
            <div class="table-wrap">
              <table class="data">
                <thead><tr><th>Plan ID</th><th>Name</th><th>Type</th><th>Carrier</th><th>Situs</th><th>From</th></tr></thead>
                <tbody>
                  @for (n of p.newPlans; track n.code) {
                    <tr><td class="strong">{{ n.code }}</td><td>{{ n.name }}</td><td>{{ n.benefitTypeCode }}</td><td>{{ facade.carrierName(n.offeringCarrierId) }}</td><td>{{ n.situs }}</td><td>{{ n.effectiveDate | day }}</td></tr>
                  } @empty { <tr><td colspan="6" class="empty">No new plans.</td></tr> }
                </tbody>
              </table>
            </div>
          </section>

          <section class="card">
            <div class="card-head"><h2>Renamed and going away</h2></div>
            <div class="table-wrap">
              <table class="data">
                <thead><tr><th>Plan ID</th><th>Change</th><th>Detail</th></tr></thead>
                <tbody>
                  @for (r of p.renamedPlans; track r.planCode) {
                    <tr><td class="strong">{{ r.planCode }}</td><td><span class="chip violet">Renamed</span></td><td>“{{ r.currentName }}” → “{{ r.newName }}”</td></tr>
                  }
                  @for (g of p.goingAwayPlans; track g.planCode) {
                    <tr><td class="strong">{{ g.planCode }}</td>
                      <td><span class="chip" [class]="'chip ' + (g.decision === 'CONFIRMED' ? 'blue' : g.decision === 'KEPT' ? 'green' : 'amber')">{{ g.decision === 'CONFIRMED' ? 'Ends before the new plan year' : g.decision === 'KEPT' ? 'Kept' : 'Undecided' }}</span></td>
                      <td>{{ g.source === 'MANUAL' ? 'Ended manually' : 'No longer in BPL' }}@if (g.reason) { · “{{ g.reason }}” } · {{ g.decidedBy || '—' }}</td></tr>
                  }
                  @if (!p.renamedPlans.length && !p.goingAwayPlans.length) { <tr><td colspan="3" class="empty">No renamed or going-away plans.</td></tr> }
                </tbody>
              </table>
            </div>
          </section>

          <section class="card">
            <div class="card-head"><h2>Configuration changed in this setup</h2><span class="small muted">Everything effective from the start of the new plan year or ending the day before the new plan year starts</span></div>
            <app-audit-table [entries]="p.configurationChanges" />
          </section>
        </div>
        <aside class="side">
          <section class="card pad">
            <h2>Comparisons</h2>
            <span class="small muted">Against the same quarter of the prior plan year and the previous quarter.</span>
            <app-check-list [checks]="p.comparisons" />
          </section>
          <section class="card pad">
            <h2>Warnings</h2>
            <app-check-list [checks]="p.warnings" />
          </section>
        </aside>
      </div>
    } @else {
      <div class="card empty">Loading preview…</div>
    }

    @if (returning(); as r) {
      <app-modal heading="Return the setup" (closed)="returning.set(null)">
        <p class="muted" style="margin: 0">Completed work is kept. The setup goes back to the chosen phase and must pass its checks again.</p>
        <label class="field"><span>Return to</span>
          <select class="select" [(ngModel)]="r.phase">
            @for (ph of returnPhases; track ph) { <option [value]="ph">Phase {{ ph.slice(1) }} – {{ phaseName(ph) }}</option> }
          </select>
        </label>
        <label class="field"><span>Reason</span><textarea class="textarea" [(ngModel)]="r.reason"></textarea></label>
        <div footer>
          <button type="button" class="btn" (click)="returning.set(null)">Cancel</button>
          <button type="button" class="btn primary" [disabled]="!r.reason.trim()" (click)="setup.returnTo(r.phase, r.reason, closeReturning)">Return setup</button>
        </div>
      </app-modal>
    }
  `,
})
export class Review {
  protected readonly setup = inject(SetupFacade);
  protected readonly facade = inject(ReviewFacade);
  private readonly router = inject(Router);
  private readonly confirmations = inject(Confirmations);
  protected readonly phaseName = phaseName;
  protected readonly returnPhases: UserPhase[] = ['P02', 'P03', 'P04'];
  protected readonly returning = signal<{ phase: UserPhase; reason: string } | null>(null);
  protected readonly closeReturning = () => this.returning.set(null);

  protected approve() {
    this.confirmations.ask({
      heading: 'Approve this setup',
      message: 'BPL is checked for changes, then every plan of this setup is activated together from the first day of the new plan year.',
      action: 'Approve',
      tone: 'primary',
    }, () => this.setup.approve(() => this.router.navigate(['/setups', this.setup.id(), 'overview'])));
  }
}
