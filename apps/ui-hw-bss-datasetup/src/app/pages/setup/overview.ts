import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { phaseName } from '../../core/labels';
import { Issue } from '../../core/models';
import { Session } from '../../core/session';
import { AuditTable } from '../../shared/audit-table';
import { CheckList } from '../../shared/check-list';
import { Modal } from '../../shared/modal';
import { DayPipe } from '../../shared/pipes';
import { OverviewFacade } from './overview.facade';
import { SetupFacade } from './setup.facade';

/** FR-03, FR-05 — load summary, open issues, phase history and, when finished, the outcome. */
@Component({
  selector: 'app-overview',
  imports: [FormsModule, RouterLink, Modal, CheckList, AuditTable, DayPipe],
  providers: [OverviewFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (setup.setup(); as s) {
      <div class="split">
        <div class="main">
          @if (setup.loadSummary(); as l) {
            <div class="grid-tiles">
              <div class="tile"><span class="label"><span class="dot" style="background: #5B8FD6"></span>New</span><span class="value">{{ l.counts.NEW }}</span><span class="small muted">Inactive until activation</span></div>
              <div class="tile"><span class="label"><span class="dot" style="background: #9AA3AE"></span>Continuing</span><span class="value">{{ l.counts.CONTINUING }}</span><span class="small muted">Unchanged</span></div>
              <div class="tile"><span class="label"><span class="dot" style="background: #8A6BD1"></span>Renamed</span><span class="value">{{ l.counts.CONTINUING_RENAMED }}</span><span class="small muted">New name from the start of the new plan year</span></div>
              <div class="tile"><span class="label"><span class="dot" style="background: #D9A441"></span>Going away</span><span class="value">{{ l.counts.GOING_AWAY }}</span><span class="small muted">If confirmed, ends the day before the new plan year starts</span></div>
              <div class="tile"><span class="label"><span class="dot" style="background: #D2727A"></span>Unresolved</span><span class="value">{{ l.plansWithoutCarrier }}</span><span class="small muted">Need a carrier</span></div>
            </div>

            @if (facade.inProgress()) {
            <section class="card pad">
              <div class="row between"><h2>What needs attention</h2>
                @if (facade.nextTab(); as t) { <a class="btn soft sm" [routerLink]="['..', t]">Go to {{ phaseName(s.currentPhase) }}</a> }
              </div>
              <ul class="stack" style="list-style: none; margin: 0; padding: 0">
                @if (l.newBenefitTypes.length) {
                  <li class="inset row between"><span><strong>New benefit types from BPL:</strong> {{ l.newBenefitTypes.join(', ') }}</span><a [routerLink]="['..', 'benefit-types-carriers']" class="small">Review mapping</a></li>
                }
                @if (l.unmappedBplCarriers.length) {
                  <li class="inset row between"><span><strong>BPL carriers without an offering carrier:</strong> {{ l.unmappedBplCarriers.join(', ') }}</span><a [routerLink]="['..', 'benefit-types-carriers']" class="small">Create carrier</a></li>
                }
                @if (l.plansWithoutCarrier) {
                  <li class="inset row between"><span><strong>{{ l.plansWithoutCarrier }} new plan(s) without a carrier</strong></span><a [routerLink]="['..', 'plans']" class="small">Assign carriers</a></li>
                }
                @if (facade.pendingGoingAway()) {
                  <li class="inset row between"><span><strong>{{ facade.pendingGoingAway() }} going-away plan(s) to decide</strong></span><a [routerLink]="['..', 'plans']" class="small">Decide</a></li>
                }
                @for (i of l.issues; track i.id) {
                  <li class="inset row between">
                    <span><span class="tag amber">{{ i.code }}</span> <strong>{{ i.planCode }}</strong> — {{ i.message }}</span>
                    @if (session.can('request:admin') && facade.canResolveIssues()) { <button type="button" class="btn sm" (click)="resolving.set({ issue: i, reason: '' })">Resolve</button> }
                  </li>
                }
                @if (!facade.attentionCount()) { <li class="notice ok">Nothing open from the BPL load.</li> }
              </ul>
            </section>
            }
          } @else {
            <section class="card pad"><h2>Load summary</h2><span class="muted">The summary appears once BPL data is loaded.</span></section>
          }

          @if (facade.reconciliation(); as r) {
            <section class="card pad">
              <div class="row between"><h2>Reconciliation</h2><span class="small muted">Run {{ r.runAt | day }}</span></div>
              <app-check-list [checks]="r.checks" />
            </section>
          }

          @if (facade.cancelReport(); as c) {
            <section class="card pad">
              <h2>Cancel report</h2>
              <span class="muted">Cancelled by {{ c.cancelledBy }} on {{ c.cancelledAt | day }} — “{{ c.reason }}”. The configuration changes below stayed in place; review them manually.</span>
            </section>
            <section class="card"><app-audit-table [entries]="c.configurationLeftInPlace" /></section>
          }
        </div>

        <aside class="side">
          <section class="card pad">
            <h2>Key dates</h2>
            <dl class="stack" style="margin: 0">
              <div class="row between"><dt class="muted">Plan year</dt><dd style="margin: 0">{{ s.planYearStart | day }} – {{ s.planYearEnd | day }}</dd></div>
              <div class="row between"><dt class="muted">Created</dt><dd style="margin: 0">{{ s.createdAt | day }}</dd></div>
              <div class="row between"><dt class="muted">BPL pulled</dt><dd style="margin: 0">{{ s.bplPulledAt | day }}</dd></div>
              <div class="row between"><dt class="muted">Approved</dt><dd style="margin: 0">{{ s.approvedAt | day }}</dd></div>
              <div class="row between"><dt class="muted">Activated</dt><dd style="margin: 0">{{ s.activatedAt | day }}</dd></div>
              <div class="row between"><dt class="muted">Completed</dt><dd style="margin: 0">{{ s.completedAt | day }}</dd></div>
            </dl>
          </section>
          <section class="card pad">
            <h2>Phase history</h2>
            <ul class="stack" style="list-style: none; margin: 0; padding: 0">
              @for (h of facade.history(); track h.id) {
                <li class="row top" style="flex-wrap: nowrap; gap: 10px">
                  <span class="dot" style="background: #9CC9C3; margin-top: 6px"></span>
                  <div class="stack tight"><span>{{ h.text }}</span><span class="small muted">{{ h.actedAt | day }} · {{ h.actor }}</span></div>
                </li>
              } @empty { <li class="muted small">No history yet.</li> }
            </ul>
          </section>
        </aside>
      </div>
    }

    @if (resolving(); as r) {
      <app-modal heading="Resolve load issue" (closed)="resolving.set(null)">
        <p style="margin: 0"><span class="tag amber">{{ r.issue.code }}</span> <strong>{{ r.issue.planCode }}</strong> — {{ r.issue.message }}</p>
        <label class="field"><span>How it was resolved</span><textarea class="textarea" [(ngModel)]="r.reason" placeholder="e.g. BPL confirmed a new plan ID will be sent"></textarea></label>
        <div footer>
          <button type="button" class="btn" (click)="resolving.set(null)">Cancel</button>
          <button type="button" class="btn primary" [disabled]="!r.reason.trim()" (click)="resolve(r.issue, r.reason)">Resolve</button>
        </div>
      </app-modal>
    }
  `,
})
export class Overview {
  protected readonly setup = inject(SetupFacade);
  protected readonly facade = inject(OverviewFacade);
  protected readonly session = inject(Session);
  protected readonly phaseName = phaseName;
  protected readonly resolving = signal<{ issue: Issue; reason: string } | null>(null);

  protected resolve(issue: Issue, reason: string) {
    this.setup.resolveIssue(issue, reason, () => this.resolving.set(null));
  }
}
