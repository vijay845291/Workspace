import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { PlanMappingApi } from '../../core/api/plan-mapping.api';
import { SetupApi } from '../../core/api/setup.api';
import { calls } from '../../core/calls';
import { STATUS, phaseName } from '../../core/labels';
import { CancelReport, Phase, PhaseChange, Report, RequestStatus } from '../../core/models';
import { SetupFacade } from './setup.facade';
import { tabOf } from './setup-tabs';

const IN_PROGRESS: RequestStatus[] = ['MAPPING', 'CONFIGURING', 'RETURNED', 'AWAITING_APPROVAL'];

export interface HistoryLine { id: number; text: string; actedAt: string; actor: string; }

/** Overview tab: load summary attention list, phase history and the outcome reports (FR-03, FR-05). */
@Injectable()
export class OverviewFacade {
  private readonly api = inject(SetupApi);
  private readonly planMappingApi = inject(PlanMappingApi);
  private readonly setupFacade = inject(SetupFacade);
  private readonly call = calls();

  readonly history = signal<HistoryLine[]>([]);
  readonly pendingGoingAway = signal(0);
  readonly reconciliation = signal<Report | null>(null);
  readonly cancelReport = signal<CancelReport | null>(null);

  readonly inProgress = computed(() => {
    const status = this.setupFacade.status();
    return !!status && IN_PROGRESS.includes(status);
  });
  readonly nextTab = computed(() => {
    const s = this.setupFacade.setup();
    return s && IN_PROGRESS.includes(s.status) ? tabOf(s.currentPhase) : null;
  });
  readonly attentionCount = computed(() => {
    const l = this.setupFacade.loadSummary();
    if (!l) return 0;
    return l.newBenefitTypes.length + l.unmappedBplCarriers.length + l.plansWithoutCarrier + l.issues.length + this.pendingGoingAway();
  });
  readonly canResolveIssues = computed(() => this.setupFacade.editable('P02'));

  constructor() {
    effect(() => {
      this.setupFacade.version();
      const s = this.setupFacade.setup();
      if (s) untracked(() => this.load(s.id, s.status));
    });
  }

  private load(id: number, status: RequestStatus) {
    this.call(this.api.phaseHistory(id), (h) => this.history.set(h.slice().reverse().map(toHistoryLine)));
    if (this.setupFacade.setup()?.bplPulledAt) this.call(this.planMappingApi.summary(id), (m) => this.pendingGoingAway.set(m.goingAway.pending));
    if (status === 'COMPLETED') this.call(this.api.report(id, 'reconciliation'), (r) => this.reconciliation.set(r));
    if (status === 'CANCELLED') this.call(this.api.report(id, 'cancellation'), (c) => this.cancelReport.set(c));
  }
}

/** Adapter: one phase or status change as one readable line. */
function toHistoryLine(change: PhaseChange, index: number): HistoryLine {
  return { id: index, text: describe(change), actedAt: change.actedAt, actor: change.actor };
}

function describe(c: PhaseChange): string {
  if (c.type === 'STATUS') {
    const status = c.to as RequestStatus;
    return `${STATUS[status]?.label ?? status}${c.reason ? ` (${c.reason})` : ''}`;
  }
  if (c.reason) return `Returned to ${phaseName(c.to as Phase)}: ${c.reason}`;
  if (c.from && c.to && c.from < c.to) return `Completed ${phaseName(c.from as Phase)}`;
  return `Phase → ${phaseName(c.to as Phase)}`;
}
