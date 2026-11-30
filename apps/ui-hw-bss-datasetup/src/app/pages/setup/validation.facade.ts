import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { ValidationApi } from '../../core/api/validation.api';
import { calls } from '../../core/calls';
import { CheckResult, Report, RunSummary, Stage } from '../../core/models';
import { Session } from '../../core/session';
import { Toasts } from '../../core/toast';
import { SetupFacade } from './setup.facade';

const PHASE_STAGES: Stage[] = ['P02', 'P03', 'P04'];

export interface ReportTally { blocking: number; warnings: number; information: number; passed: number; notRun: number; }

/** Validation tab: run any stage or area of the rule library and browse stored runs (FR-40, FR-41). */
@Injectable()
export class ValidationFacade {
  private readonly api = inject(ValidationApi);
  private readonly setup = inject(SetupFacade);
  private readonly session = inject(Session);
  private readonly toasts = inject(Toasts);
  private readonly call = calls();

  readonly stage = signal<Stage>('P02');
  readonly area = signal('');
  readonly runs = signal<RunSummary[]>([]);
  readonly report = signal<Report | null>(null);
  readonly selectedRun = signal<number | null>(null);
  readonly running = signal(false);

  /** Validation needs loaded BPL data. */
  readonly canRun = computed(() => this.session.can('validation:run') && !!this.setup.setup()?.bplPulledAt);
  readonly tally = computed<ReportTally | null>(() => {
    const r = this.report();
    return r && tallyOf(r.checks);
  });

  constructor() {
    effect(() => {
      this.setup.version();
      const s = this.setup.setup();
      if (!s) return;
      untracked(() => {
        if (PHASE_STAGES.includes(s.currentPhase as Stage) && !this.report()) this.stage.set(s.currentPhase as Stage);
        this.call(this.api.runs(s.id), (runs) => {
          this.runs.set(runs);
          if (!this.selectedRun() && runs.length) this.open(runs[0].id);
        });
      });
    });
  }

  run() {
    this.running.set(true);
    this.call(this.api.run(this.setup.id(), this.stage(), this.area() || null), (r) => {
      this.running.set(false);
      this.report.set(r);
      this.selectedRun.set(r.runId ?? null);
      const blocking = tallyOf(r.checks).blocking;
      this.toasts.success('Validation finished', blocking ? `${blocking} blocking rule(s) failed` : 'No blocking failures');
      this.call(this.api.runs(this.setup.id()), (runs) => this.runs.set(runs));
    }, () => this.running.set(false));
  }

  open(runId: number) {
    this.selectedRun.set(runId);
    this.call(this.api.detail(runId), (d) => {
      this.report.set(d.report);
      this.stage.set(d.run.stage);
      this.area.set(d.run.area ?? '');
    });
  }
}

function tallyOf(checks: CheckResult[]): ReportTally {
  const count = (...results: CheckResult['result'][]) => checks.filter((c) => results.includes(c.result)).length;
  return { blocking: count('FAIL', 'ERROR'), warnings: count('WARN'), information: count('INFO'), passed: count('PASS'), notRun: count('NOT_RUN') };
}
