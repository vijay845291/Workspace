import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { STATUS, phaseName } from '../../core/labels';
import { CheckResult, Report, UserPhase } from '../../core/models';
import { blockingOf } from '../../core/checks';
import { CheckList } from '../../shared/check-list';
import { Crumbs, homeTrail } from '../../shared/crumbs';
import { Confirmations } from '../../shared/confirm';
import { Modal } from '../../shared/modal';
import { DayPipe } from '../../shared/pipes';
import { PhaseTracker } from './phase-tracker';
import { GatedPhase, SetupFacade } from './setup.facade';
import { tabOf, tabOfRule } from './setup-tabs';

/** The setup workspace: header, actions, phase tracker and the section tabs (FR-03, FR-21..34). */
@Component({
  selector: 'app-setup-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, FormsModule, Modal, CheckList, DayPipe, PhaseTracker, Crumbs],
  providers: [SetupFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="page">
      <app-crumbs [title]="crumbTitle()" [trail]="trail" [heading]="false" />

      @if (s(); as s) {
        <section class="card pad" style="padding: 24px 28px; gap: 22px">
          <div class="row between top">
            <div class="stack tight">
              <div class="row">
                <h1>{{ s.exchange }} · {{ s.quarter }} · Plan year {{ s.planYear }}</h1>
                <span class="chip" [class]="'chip ' + STATUS[s.status].tone">{{ STATUS[s.status].label }}</span>
                @if (facade.moving()) { <span class="small muted">updating automatically…</span> }
              </div>
              <div class="row small muted" style="gap: 6px 20px">
                <span>Setup #{{ s.id }}@if (s.attemptNo > 1) { · attempt {{ s.attemptNo }} }</span>
                <span>Starts <strong style="color: var(--text)">{{ s.planYearStart | day }}</strong> · ends {{ s.planYearEnd | day }}</span>
                @if (s.bplPulledAt) { <span>BPL pulled {{ s.bplPulledAt | day }}</span> }
                <span>Created by {{ s.createdBy }}</span>
                @if (s.approvedBy) { <span>Approved by {{ s.approvedBy }}</span> }
              </div>
            </div>
            <div class="row">
              @if (facade.canRePull()) { <button type="button" class="btn" [disabled]="facade.busy()" (click)="rePull()">Re-pull BPL</button> }
              @if (facade.canRetry()) { <button type="button" class="btn" [disabled]="facade.busy()" (click)="facade.retry()">Retry</button> }
              @if (facade.canCancel()) { <button type="button" class="btn danger" [disabled]="facade.busy()" (click)="cancelReason.set('')">Cancel setup</button> }
              @if (facade.canApprove() && !onReviewTab()) { <a class="btn primary" [routerLink]="['review']">Review &amp; approve</a> }
              @if (facade.completablePhase(); as phase) {
                @if (facade.completeGate(); as g) {
                  <div class="stack tight" style="align-items: flex-end">
                    @switch (g.kind) {
                      @case ('checking') {
                        <button type="button" class="btn primary" disabled>Checking…</button>
                        <span class="small muted">Running the Phase {{ phase.slice(1) }} checks</span>
                      }
                      @case ('unchecked') {
                        <button type="button" class="btn primary" [disabled]="facade.busy()" (click)="checkAndComplete(g.phase)">Check and complete</button>
                        <span class="small muted">Runs the checks first; completes only if they pass</span>
                      }
                      @case ('blocked') {
                        <button type="button" class="btn primary" disabled aria-describedby="why-blocked">Complete Phase {{ phase.slice(1) }}</button>
                        <span class="small" style="color: var(--red)" id="why-blocked">{{ blockedText() }} · <button type="button" class="link" (click)="showBlockers(g.phase)">see why</button></span>
                      }
                      @case ('clear') {
                        <button type="button" class="btn primary" [disabled]="facade.busy()" (click)="confirmComplete(g.phase)">Complete Phase {{ phase.slice(1) }}</button>
                        <span class="small" style="color: var(--green)">All Phase {{ phase.slice(1) }} checks pass</span>
                      }
                    }
                  </div>
                } @else {
                  <button type="button" class="btn primary" [disabled]="facade.busy()" (click)="complete(phase)">Complete Phase {{ phase.slice(1) }}</button>
                }
              }
            </div>
          </div>

          @if (s.status === 'FAILED' && s.failureCause) { <div class="notice error"><strong>Failed.</strong> {{ s.failureCause }}</div> }
          @if (s.status === 'RETURNED') { <div class="notice warn"><strong>Returned to {{ phaseName(s.returnedToPhase) }}.</strong> {{ s.returnReason }}</div> }
          @if (s.status === 'PENDING' || s.status === 'IN_PROGRESS') { <div class="notice info">BPL data is being read and loaded. This page refreshes on its own.</div> }
          @if (s.status === 'ACTIVATING') { <div class="notice info">Approved. The setup is being activated and reconciled.</div> }

          <app-phase-tracker [steps]="facade.steps()" />
        </section>

        <nav class="tabs" aria-label="Setup sections">
          <a routerLink="overview" routerLinkActive="active">Overview</a>
          <a routerLink="benefit-types-carriers" routerLinkActive="active">Benefit types and carriers</a>
          <a routerLink="plans" routerLinkActive="active">Plan mapping</a>
          <a routerLink="plan-year" routerLinkActive="active">Plan-year setup</a>
          <a routerLink="validation" routerLinkActive="active">Validation</a>
          <a routerLink="review" routerLinkActive="active">Review &amp; compare</a>
          <a routerLink="history" routerLinkActive="active">History</a>
        </nav>
        <router-outlet />
      } @else {
        <div class="card empty">Loading setup…</div>
      }
    </main>

    @if (facade.phaseFailure(); as f) {
      <app-modal [heading]="'Phase ' + f.phase.slice(1) + ' cannot be completed yet'" [wide]="true" (closed)="facade.phaseFailure.set(null)">
        <p class="muted" style="margin: 0">Fix the blocking checks below, then complete the phase again.</p>
        <app-check-list [checks]="f.checks" />
        <div footer>
          <button type="button" class="btn" (click)="facade.phaseFailure.set(null)">Close</button>
          <button type="button" class="btn soft" (click)="goFix(f.checks)">Go to the first issue</button>
        </div>
      </app-modal>
    }

    @if (cancelReason() !== null) {
      <app-modal heading="Cancel this setup" (closed)="cancelReason.set(null)">
        <div class="notice warn">The setup’s new plans and their names, regions and base plans are removed. Configuration changed during the setup stays and is listed in the cancel report for review.</div>
        <label class="field"><span>Reason</span><textarea class="textarea" [ngModel]="cancelReason()" (ngModelChange)="cancelReason.set($event)"></textarea></label>
        <div footer>
          <button type="button" class="btn" (click)="cancelReason.set(null)">Keep setup</button>
          <button type="button" class="btn danger" [disabled]="!cancelReason()?.trim() || facade.busy()" (click)="cancel()">Cancel setup</button>
        </div>
      </app-modal>
    }
  `,
})
export class SetupShell {
  readonly id = input.required<string>();
  protected readonly facade = inject(SetupFacade);
  private readonly router = inject(Router);
  private readonly confirmations = inject(Confirmations);
  protected readonly STATUS = STATUS;
  protected readonly phaseName = phaseName;
  protected readonly s = this.facade.setup;
  protected readonly trail = homeTrail({ label: 'Setups', link: '/setups' });
  protected readonly crumbTitle = computed(() => {
    const s = this.s();
    return s ? `Setup #${s.id} · ${s.exchange} · ${s.quarter} · ${s.planYear}` : 'Setup';
  });
  /** Text of the cancel reason while the cancel dialog is open. */
  protected readonly cancelReason = signal<string | null>(null);
  protected readonly onReviewTab = toSignal(
    this.router.events.pipe(filter((e) => e instanceof NavigationEnd), map(() => this.isReviewUrl())),
    { initialValue: this.isReviewUrl() },
  );

  constructor() {
    effect(() => {
      const id = Number(this.id());
      untracked(() => this.facade.open(id));
    });
  }

  protected readonly blockedText = computed(() => {
    const g = this.facade.completeGate();
    const n = g?.kind === 'blocked' ? g.checks : 0;
    return `Blocked by ${n} check${n === 1 ? '' : 's'}`;
  });

  /** Before the first check result: run the checks, then complete only if they pass (design 4.1). */
  protected checkAndComplete(phase: GatedPhase) {
    this.facade.runChecks(phase, (report: Report) => {
      if (blockingOf(report).length) this.showBlockers(phase);
      else this.confirmComplete(phase);
    });
  }

  /** The server runs the checks again on completion; its 422 dialog stays the final word. */
  protected confirmComplete(phase: GatedPhase) {
    this.confirmations.ask({
      heading: `Complete Phase ${phase.slice(1)}?`,
      message: `The server runs the Phase ${phase.slice(1)} checks again before it completes the phase. ${phase === 'P02' ? 'Plan mapping (Phase 03)' : 'Plan-year setup (Phase 04)'} opens next.`,
      action: `Complete Phase ${phase.slice(1)}`,
      tone: 'primary',
    }, () => this.complete(phase));
  }

  /** Opens the tab of the phase and brings its blocker panel into view. */
  protected showBlockers(phase: GatedPhase) {
    this.router.navigate(['/setups', this.facade.id(), tabOf(phase)]).then(() => setTimeout(() => {
      const panel = document.getElementById(`blockers-${phase}`);
      panel?.scrollIntoView({ behavior: 'smooth', block: 'center' });
      (panel?.querySelector<HTMLElement>('.bl-list .link') ?? panel?.querySelector<HTMLElement>('button'))?.focus({ preventScroll: true });
    }));
  }

  protected complete(phase: UserPhase) {
    this.facade.completePhase(phase, (s) =>
      this.router.navigate(['/setups', s.id, s.status === 'AWAITING_APPROVAL' ? 'review' : tabOf(s.currentPhase)]));
  }

  protected goFix(checks: CheckResult[]) {
    this.facade.phaseFailure.set(null);
    this.router.navigate(['/setups', this.facade.id(), tabOfRule(checks[0]?.checkId ?? '')]);
  }

  protected rePull() {
    this.confirmations.ask({
      heading: 'Re-pull BPL data',
      message: 'BPL data is read again. Unchanged plans keep their work; if BPL changed, the setup goes back to Plan mapping.',
      action: 'Re-pull BPL',
      tone: 'primary',
    }, () => this.facade.rePull());
  }

  protected cancel() {
    const reason = this.cancelReason() ?? '';
    this.facade.cancel(reason, () => {
      this.cancelReason.set(null);
      this.router.navigate(['/setups', this.facade.id(), 'history']);
    });
  }

  private isReviewUrl() {
    return this.router.url.endsWith('/review');
  }
}
