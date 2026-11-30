import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { RunSummary } from '../../core/models';
import { DayPipe } from '../../shared/pipes';
import { OUTCOME_TONE, TRIGGER, areaLabel, stageLabel } from './validation-labels';

/** Stored validation runs of a setup, newest first (FR-41). */
@Component({
  selector: 'app-run-history',
  imports: [DayPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card">
      <div class="card-head"><h2>Run history</h2><span class="small muted">{{ runs().length }} runs</span></div>
      <ul class="stack" style="list-style: none; margin: 0; padding: 12px">
        @for (run of runs(); track run.id) {
          <li>
            <button type="button" class="inset" style="width: 100%; text-align: left; background: none; cursor: pointer; font: inherit"
                    [style.border-color]="selected() === run.id ? 'var(--accent-line)' : null" (click)="choose.emit(run.id)">
              <div class="row between">
                <span class="strong">{{ stageLabel(run.stage) }}@if (run.area) { · {{ areaLabel(run.area) }} }</span>
                <span class="chip" [class]="'chip ' + OUTCOME_TONE[run.outcome]">{{ run.outcome }}</span>
              </div>
              <span class="sub">{{ TRIGGER[run.trigger] }} · {{ run.startedBy }} · {{ run.startedAt | day }}</span>
              <span class="sub" style="color: var(--text-2)">{{ run.blockingFailures }} blocking · {{ run.warnings }} warnings · {{ run.passed }} passed</span>
            </button>
          </li>
        } @empty { <li class="small muted">No runs yet. Validation runs automatically after the BPL load.</li> }
      </ul>
    </section>
  `,
})
export class RunHistory {
  readonly runs = input.required<RunSummary[]>();
  readonly selected = input<number | null>(null);
  readonly choose = output<number>();
  protected readonly stageLabel = stageLabel;
  protected readonly areaLabel = areaLabel;
  protected readonly TRIGGER = TRIGGER;
  protected readonly OUTCOME_TONE = OUTCOME_TONE;
}
