import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CheckList } from '../../shared/check-list';
import { DayPipe } from '../../shared/pipes';
import { RunHistory } from './run-history';
import { ValidationFacade } from './validation.facade';
import { AREAS, STAGES, areaLabel, stageLabel } from './validation-labels';

/** FR-40, FR-41 — run any stage or area of the rule library (read only) and browse every stored run. */
@Component({
  selector: 'app-validation',
  imports: [FormsModule, CheckList, DayPipe, RunHistory],
  providers: [ValidationFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="split">
      <div class="main">
        <section class="card">
          <div class="card-head">
            <div class="stack tight">
              <h2>Run validation</h2>
              <span class="small muted">Rules only read data. Each run is stored with the rule versions it used.</span>
            </div>
            @if (facade.canRun()) {
              <div class="row">
                <select class="select" style="width: 170px" aria-label="Area" [ngModel]="facade.area()" (ngModelChange)="facade.area.set($event)">
                  <option value="">All areas</option>
                  @for (a of areas; track a) { <option [value]="a">{{ areaLabel(a) }}</option> }
                </select>
                <button type="button" class="btn primary sm" [disabled]="facade.running()" (click)="facade.run()">{{ facade.running() ? 'Running…' : 'Run now' }}</button>
              </div>
            }
          </div>
          <div class="card-bar" role="group" aria-label="Stage">
            @for (s of stages; track s.code) {
              <button type="button" class="pill" [class.on]="facade.stage() === s.code" (click)="facade.stage.set(s.code)">{{ s.label }}</button>
            }
          </div>
          <div style="padding: 16px 20px" class="stack">
            @if (facade.report(); as r) {
              @if (facade.tally(); as t) {
                <div class="row">
                  <span class="chip red">{{ t.blocking }} blocking</span>
                  <span class="chip amber">{{ t.warnings }} warnings</span>
                  <span class="chip blue">{{ t.information }} information</span>
                  <span class="chip green">{{ t.passed }} passed</span>
                  <span class="chip">{{ t.notRun }} not run</span>
                  <span class="spacer"></span>
                  <span class="small muted">{{ stageLabel(r.stage) }} · {{ r.runAt | day }}@if (r.runId) { · run #{{ r.runId }} }</span>
                </div>
              }
              <app-check-list [checks]="r.checks" />
            } @else {
              <span class="muted">Choose a run on the right, or run a stage now.</span>
            }
          </div>
        </section>
      </div>

      <aside class="side">
        <app-run-history [runs]="facade.runs()" [selected]="facade.selectedRun()" (choose)="facade.open($event)" />
      </aside>
    </div>
  `,
})
export class Validation {
  protected readonly facade = inject(ValidationFacade);
  protected readonly stages = STAGES;
  protected readonly areas = AREAS;
  protected readonly stageLabel = stageLabel;
  protected readonly areaLabel = areaLabel;
}
