import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { PhaseStep } from './setup.facade';

/** The six phases of a setup with their state. */
@Component({
  selector: 'app-phase-tracker',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ol class="phases" aria-label="Phases">
      @for (p of steps(); track p.code) {
        <li [class]="p.state">
          <div class="row" style="gap: 10px"><span class="phase-dot">{{ p.state === 'done' ? '✓' : p.code.slice(2) }}</span><span class="phase-no">PHASE {{ p.code.slice(1) }}</span></div>
          <span class="strong">{{ p.name }}</span>
          <span class="small muted">{{ p.note }}</span>
        </li>
      }
    </ol>
  `,
})
export class PhaseTracker {
  readonly steps = input.required<PhaseStep[]>();
}
