import { HttpErrorResponse } from '@angular/common/http';
import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subject, catchError, groupBy, map, mergeMap, of, switchMap, tap, timer } from 'rxjs';
import { SetupApi } from '../../core/api/setup.api';
import { calls } from '../../core/calls';
import { ChecksState, NOT_CHECKED, blockingOf, lastRun } from '../../core/checks';
import { PHASES, STATUS, phaseName } from '../../core/labels';
import { CheckResult, Issue, LoadSummary, Phase, Problem, Report, RequestStatus, Setup, UserPhase } from '../../core/models';
import { Session } from '../../core/session';
import { Toasts } from '../../core/toast';

const EDITABLE: RequestStatus[] = ['MAPPING', 'CONFIGURING', 'RETURNED'];
const MOVING: RequestStatus[] = ['PENDING', 'IN_PROGRESS', 'ACTIVATING'];
const NOT_CANCELLABLE: RequestStatus[] = ['IN_PROGRESS', 'ACTIVATING', 'COMPLETED', 'CANCELLED'];
const COMPLETABLE_PHASES: readonly Phase[] = ['P02', 'P03', 'P04'];
/** The setup data every tab reads; phase history is read by the Overview tab only. */
const POLL_EVERY_MS = 4000;
/** Checks run again this long after a successful change on a tab (design 4.1). */
const RECHECK_AFTER_MS = 1000;

/** Phases whose Complete button follows the blocker panel (X2); Phase 04 completion runs full validation instead. */
export type GatedPhase = 'P02' | 'P03';
export const isGated = (p: Phase | null): p is GatedPhase => p === 'P02' || p === 'P03';

/** The Complete button: before the first check, while checking, blocked by checks, or clear. */
export type CompleteGate = { phase: GatedPhase } & ({ kind: 'unchecked' } | { kind: 'checking' } | { kind: 'blocked'; checks: number } | { kind: 'clear' });

interface CheckRequest { phase: GatedPhase; delay: number; then?: (report: Report) => void; }

export interface PhaseStep { code: Phase; name: string; state: 'done' | 'current' | 'failed' | 'todo'; note: string; }
export interface PhaseFailure { phase: Phase; checks: CheckResult[]; }

/**
 * Setup feature facade: the open setup, its workflow guards and its workflow actions (FR-03, FR-21..34).
 * Provided by the setup shell and shared with its tabs; polls while the system is loading or activating.
 */
@Injectable()
export class SetupFacade {
  private readonly api = inject(SetupApi);
  private readonly session = inject(Session);
  private readonly toasts = inject(Toasts);
  private readonly call = calls();
  private timer: ReturnType<typeof setInterval> | null = null;

  /** What the BPL load produced (FR-05); null until BPL data is loaded. */
  readonly loadSummary = signal<LoadSummary | null>(null);
  readonly setup = signal<Setup | null>(null);
  /** Bumped after any change so tab facades reload their own data. */
  readonly version = signal(0);
  readonly busy = signal(false);
  /** Blocking exit checks of the last phase the user tried to complete. */
  readonly phaseFailure = signal<PhaseFailure | null>(null);
  /** The latest checks of Phase 02 and Phase 03, shown by the blocker panels and gating "Complete" (FR-21). */
  readonly checks = signal<Record<GatedPhase, ChecksState>>({ P02: NOT_CHECKED, P03: NOT_CHECKED });
  private readonly checkRequests = new Subject<CheckRequest>();

  readonly id = computed(() => this.setup()?.id ?? 0);
  readonly status = computed(() => this.setup()?.status ?? null);
  readonly moving = computed(() => this.isStatus(MOVING));
  readonly locked = computed(() => this.isStatus(['AWAITING_APPROVAL', 'ACTIVATING']));

  readonly canRePull = computed(() => this.session.can('request:admin') && this.isStatus(EDITABLE));
  readonly canRetry = computed(() => this.session.can('request:admin') && this.isStatus(['FAILED']));
  readonly canCancel = computed(() => {
    const s = this.setup();
    return !!s && this.session.can('request:admin') && !s.activatedAt && !NOT_CANCELLABLE.includes(s.status);
  });
  readonly canApprove = computed(() => this.isStatus(['AWAITING_APPROVAL']) && this.session.can('request:approve'));
  /** BR: the creator of a setup cannot approve it (four-eyes). */
  readonly isCreator = computed(() => this.setup()?.createdBy?.toLowerCase() === this.session.user().id.toLowerCase());
  readonly completablePhase = computed<UserPhase | null>(() => {
    const s = this.setup();
    if (!s || !EDITABLE.includes(s.status) || !this.session.can('phase:complete')) return null;
    return isUserPhase(s.currentPhase) ? s.currentPhase : null;
  });

  readonly steps = computed<PhaseStep[]>(() => {
    const s = this.setup();
    if (!s) return [];
    const current = PHASES.findIndex((p) => p.code === s.currentPhase);
    return PHASES.map((p, i) => {
      const done = s.status === 'COMPLETED' || i < current;
      const isCurrent = !done && i === current;
      const failedHere = isCurrent && s.status === 'FAILED';
      return {
        ...p,
        state: failedHere ? 'failed' : done ? 'done' : isCurrent ? 'current' : 'todo',
        note: failedHere ? 'Failed' : done ? 'Done' : isCurrent ? STATUS[s.status].label : 'Not started',
      };
    });
  });

  /** Gate of the Complete button for a gated current phase; null for other phases. */
  readonly completeGate = computed<CompleteGate | null>(() => {
    const phase = this.completablePhase();
    if (!isGated(phase)) return null;
    const state = this.checks()[phase];
    if (state.state === 'running') return { phase, kind: 'checking' };
    if (state.state !== 'ready') return { phase, kind: 'unchecked' };
    const blocking = blockingOf(state.run.report).length;
    return blocking ? { phase, kind: 'blocked', checks: blocking } : { phase, kind: 'clear' };
  });

  constructor() {
    const destroyRef = inject(DestroyRef);
    destroyRef.onDestroy(() => this.stopPolling());
    // One run per phase at a time: a newer request (or a re-check timer) replaces the one on its way.
    this.checkRequests.pipe(
      groupBy((r) => r.phase),
      mergeMap((byPhase) => byPhase.pipe(switchMap((r) => timer(r.delay).pipe(
        tap(() => this.setChecks(r.phase, { state: 'running', last: lastRun(this.checks()[r.phase]) })),
        switchMap(() => this.api.checks(this.id(), r.phase).pipe(
          map((report) => ({ r, report })),
          catchError(() => of({ r, report: null })),
        )),
      )))),
      takeUntilDestroyed(destroyRef),
    ).subscribe(({ r, report }) => {
      this.setChecks(r.phase, report ? { state: 'ready', run: { report, at: new Date() } } : { state: 'failed' });
      if (report) r.then?.(report);
    });
  }

  /** Runs the checks of a phase now (a tab opens, Re-check, "Check and complete"). */
  runChecks(phase: GatedPhase, then?: (report: Report) => void) {
    if (this.id()) this.checkRequests.next({ phase, delay: 0, then });
  }

  /** FR-22/23: data of a phase can change while the setup is worked on and that phase has started. */
  editable(phase: Phase): boolean {
    const s = this.setup();
    return !!s && EDITABLE.includes(s.status) && s.currentPhase >= phase && this.session.can('phase:edit');
  }

  /** Why a phase is read-only, for the notice at the top of a tab (null when editable). */
  readOnlyReason(phase: Phase): string | null {
    const s = this.setup();
    if (!s) return null;
    if (!this.session.can('phase:edit')) return 'Your role can view this setup but not change it.';
    if (this.locked()) return 'The setup is in review: changes are locked until a reviewer returns it.';
    if (s.status === 'COMPLETED') return 'The setup is completed; its data is now live.';
    if (s.status === 'CANCELLED') return 'The setup was cancelled.';
    if (s.status === 'FAILED') return 'The setup failed; an Admin can retry it.';
    if (s.status === 'PENDING' || s.status === 'IN_PROGRESS') return 'BPL data is being loaded.';
    if (s.currentPhase < phase) return `This phase starts after Phase ${s.currentPhase.slice(1)} is completed.`;
    return null;
  }

  open(id: number) {
    if (id && id !== this.id()) {
      this.checks.set({ P02: NOT_CHECKED, P03: NOT_CHECKED });
      this.load(id, false);
    }
  }

  /** After a write: tell tabs to reload, reload the setup (summary, status), and re-run the checks shown. */
  changed() {
    this.version.update((v) => v + 1);
    if (!this.id()) return;
    this.load(this.id(), false);
    (Object.keys(this.checks()) as GatedPhase[])
      .filter((phase) => this.checks()[phase].state !== 'idle')
      .forEach((phase) => this.checkRequests.next({ phase, delay: RECHECK_AFTER_MS }));
  }

  completePhase(phase: UserPhase, then: (setup: Setup) => void) {
    this.busy.set(true);
    this.call(this.api.transition(this.id(), { event: 'COMPLETE_PHASE', phase }), (s) => {
      this.busy.set(false);
      this.toasts.success(`Phase ${phase.slice(1)} completed`, s.status === 'AWAITING_APPROVAL'
        ? 'Full validation passed; the setup is ready for review.'
        : `Phase ${s.currentPhase.slice(1)} – ${phaseName(s.currentPhase)} has started.`);
      this.changed();
      then(s);
    }, (e: HttpErrorResponse) => {
      this.busy.set(false);
      const problem = e.error as Problem | null;
      if (e.status === 422 && problem?.checks) {
        this.phaseFailure.set({ phase, checks: problem.checks });
        this.changed();
      }
    });
  }

  rePull() {
    this.act(this.api.transition(this.id(), { event: 'RE_PULL' }), 'BPL re-pulled', 'Unchanged plans keep their work; the setup is back in Plan mapping if BPL changed.');
  }

  retry() {
    this.act(this.api.transition(this.id(), { event: 'RETRY' }), 'Retry started');
  }

  cancel(reason: string, then: () => void) {
    this.busy.set(true);
    this.call(this.api.transition(this.id(), { event: 'CANCEL', reason: reason.trim() }), () => {
      this.busy.set(false);
      this.toasts.success('Setup cancelled', 'Configuration changed during the setup is listed on the Overview tab for review.');
      this.changed();
      then();
    }, () => this.busy.set(false));
  }

  approve(then: () => void) {
    this.busy.set(true);
    this.call(this.api.transition(this.id(), { event: 'APPROVE' }), () => {
      this.busy.set(false);
      this.toasts.success('Setup approved', 'Activation starts shortly; all new plans go live together.');
      this.changed();
      then();
    }, () => this.busy.set(false));
  }

  returnTo(phase: UserPhase, reason: string, then: () => void) {
    this.call(this.api.transition(this.id(), { event: 'RETURN', targetPhase: phase, reason: reason.trim() }), () => {
      this.toasts.success(`Returned to ${phaseName(phase)}`);
      this.changed();
      then();
    });
  }

  resolveIssue(issue: Issue, reason: string, then: () => void) {
    this.call(this.api.transition(this.id(), { event: 'RESOLVE_ISSUE', issueId: issue.id, reason: reason.trim() }), () => {
      this.toasts.success('Issue resolved');
      this.changed();
      then();
    });
  }

  private act(request: ReturnType<SetupApi['transition']>, title: string, detail?: string) {
    this.busy.set(true);
    this.call(request, () => {
      this.busy.set(false);
      this.toasts.success(title, detail);
      this.changed();
    }, () => this.busy.set(false));
  }

  private load(id: number, polling: boolean) {
    this.call(this.api.get(id, polling), (s) => {
      const changed = JSON.stringify(s) !== JSON.stringify(this.setup());
      this.setup.set(s);
      if (changed) {
        this.version.update((v) => v + 1);
        if (s.bplPulledAt) this.call(this.api.loadSummary(id), (l) => this.loadSummary.set(l));
        else this.loadSummary.set(null);
      }
      this.schedulePolling();
    });
  }

  private schedulePolling() {
    if (this.moving() && !this.timer) {
      this.timer = setInterval(() => this.load(this.id(), true), POLL_EVERY_MS);
    } else if (!this.moving()) {
      this.stopPolling();
    }
  }

  private stopPolling() {
    if (this.timer) clearInterval(this.timer);
    this.timer = null;
  }

  private setChecks(phase: GatedPhase, state: ChecksState) {
    this.checks.update((all) => ({ ...all, [phase]: state }));
  }

  private isStatus(statuses: RequestStatus[]): boolean {
    const status = this.status();
    return !!status && statuses.includes(status);
  }
}

function isUserPhase(phase: Phase): phase is UserPhase {
  return COMPLETABLE_PHASES.includes(phase);
}
