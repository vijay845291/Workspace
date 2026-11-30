import { ChangeDetectionStrategy, Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { columnLabel } from '../../core/labels';
import { ConfigColumn, ConfigGroupKey } from '../../core/config-groups';
import { ConfigRowValues } from '../../core/models';
import { ConfigGroup, PartAction } from '../../shared/config-group';
import { Confirmations } from '../../shared/confirm';
import { Modal } from '../../shared/modal';
import { DayPipe } from '../../shared/pipes';
import { UploadResults } from '../../shared/upload-results';
import { PlanYearFacade } from './plan-year.facade';
import { SectionTabs } from './section-tabs';

type RowForm = { action: PartAction; columns: ConfigColumn[]; values: ConfigRowValues };

/**
 * Phase 04 — plan-year setup (FR-15..19, BR-03, D-31): six screens (Cohorts, Rule sets, Carrier rules, Bundles,
 * Disability options, Supplements), each a list of parent rows with their parts. The open screen lives in the query
 * parameter "group", so refresh and back keep the place.
 */
@Component({
  selector: 'app-plan-year',
  imports: [FormsModule, Modal, DayPipe, UploadResults, SectionTabs, ConfigGroup],
  providers: [PlanYearFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (facade.readOnlyReason(); as r) { <div class="notice info">{{ r }}</div> }
    <section class="card">
      <div class="card-head">
        <h2>Cohort {{ facade.quarter() }} · new plan year {{ facade.planYearStart() | day }} – {{ facade.planYearEnd() | day }}</h2>
      </div>
      <app-section-tabs [sections]="facade.tabs()" [active]="facade.group().key" (chosen)="go($event)" />

      @if (!facade.loaded()) {
        <div class="empty">Loading configuration…</div>
      } @else {
        @if (facade.planYearMissing()) {
          <div class="notice warn" style="margin: 16px 20px 0; align-items: center">
            <span class="spacer">Cohort {{ facade.quarter() }} has no plan year from {{ facade.planYearStart() | day }} (COH-02). Add it to open the other screens.</span>
            @if (facade.canEdit()) { <button type="button" class="btn primary sm" (click)="addPlanYear()">Add plan year {{ facade.planYearStart() | day }} – {{ facade.planYearEnd() | day }}</button> }
          </div>
        }
        @if (facade.uploadResult(); as u) { <div style="padding: 12px 20px 0"><app-upload-results [result]="u" /></div> }
        @if (facade.view(); as v) {
          <app-config-group [view]="v" [def]="facade.group()" [display]="facade.display" [editable]="facade.canEdit()"
                            [planYearStart]="facade.planYearStart()" [selectedId]="facade.selectedId()"
                            (select)="facade.selectedId.set($event)" (add)="open($event)" (edit)="open($event)"
                            (end)="end($event)" (remove)="remove($event)" (upload)="facade.upload($event)" />
        }
      }
    </section>

    @if (form(); as f) {
      <app-modal [heading]="(f.action.row ? 'Change ' : 'Add ') + formTitle(f.action)" [wide]="true" (closed)="form.set(null)">
        @if (f.action.row && f.action.row.status === 'ACTIVE') {
          <div class="notice info">This record is in effect. Saving ends it on the day before the new plan year starts and adds the changed version from the first day of the new plan year.</div>
        }
        <div class="form-grid">
          @for (c of f.columns; track c.json) {
            @if (c.type === 'BOOLEAN') {
              <label class="check" style="align-self: end; height: 38px"><input type="checkbox" [(ngModel)]="f.values[c.json]"> {{ columnLabel(c.json) }}</label>
            } @else if (facade.optionsOf(c); as opts) {
              <label class="field"><span>{{ columnLabel(c.json) }}@if (c.required) { * }</span>
                <select class="select" [(ngModel)]="f.values[c.json]">
                  <option [ngValue]="null">Choose…</option>
                  @for (o of opts; track o.value) { <option [ngValue]="o.value">{{ o.label }}</option> }
                </select>
              </label>
            } @else {
              <label class="field"><span>{{ columnLabel(c.json) }}@if (c.required) { * }</span>
                <input class="input" [type]="c.type === 'DATE' ? 'date' : c.type === 'STRING' ? 'text' : 'number'" [attr.maxlength]="c.maxLength || null" [(ngModel)]="f.values[c.json]">
              </label>
            }
          }
        </div>
        <div footer>
          <button type="button" class="btn" (click)="form.set(null)">Cancel</button>
          <button type="button" class="btn primary" (click)="facade.save(f.action, f.values, closeForm)">Save</button>
        </div>
      </app-modal>
    }
  `,
})
export class PlanYear {
  /** Query parameter, bound by the router. */
  readonly group = input<string>();
  protected readonly facade = inject(PlanYearFacade);
  private readonly confirmations = inject(Confirmations);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  protected readonly columnLabel = columnLabel;
  protected readonly form = signal<RowForm | null>(null);
  protected readonly closeForm = () => this.form.set(null);

  constructor() {
    effect(() => {
      const group = this.group() ?? null;
      untracked(() => this.facade.select(group));
    });
  }

  protected go(group: ConfigGroupKey) {
    this.facade.select(group);
    this.router.navigate([], { relativeTo: this.route, queryParams: { group }, queryParamsHandling: 'merge' });
  }

  protected formTitle(a: PartAction) {
    const g = this.facade.group();
    return a.part ? (g.partTitles[a.part.key] ?? columnLabel(a.part.key)).toLowerCase() : g.itemName.toLowerCase();
  }

  /** Add (row null) or change a parent row or part row. */
  protected open(action: PartAction) {
    const columns = this.facade.columnsOf(action.part);
    const values: ConfigRowValues = {};
    columns.forEach((c) => (values[c.json] = action.row ? action.row[c.json] ?? (c.type === 'BOOLEAN' ? false : null) : c.type === 'BOOLEAN' ? false : null));
    this.form.set({ action, columns, values });
  }

  /** FR-16: the cohort's plan year runs from the first to the last day of the setup's new plan year. */
  protected addPlanYear() {
    this.go('cohorts');
    this.facade.withCohort((cohortId) => {
      const part = this.facade.view()?.parts.find((p) => p.key === 'planYears');
      if (!part) return;
      const columns = this.facade.columnsOf(part);
      this.form.set({ action: { part, parentId: cohortId, row: null }, columns,
        values: { startDate: this.facade.planYearStart(), endDate: this.facade.planYearEnd() } });
    });
  }

  protected end(action: PartAction) {
    this.confirmations.ask({
      heading: `End ${this.formTitle(action)}`,
      message: action.part
        ? 'The record ends the day before the new plan year starts.'
        : 'The record ends the day before the new plan year starts, together with the records that belong to it.',
      action: 'End record',
      tone: 'danger',
    }, () => this.facade.end(action));
  }

  protected remove(action: PartAction) {
    this.confirmations.ask({
      heading: `Delete ${this.formTitle(action)}`,
      message: 'The record is deleted. This cannot be undone.',
      action: 'Delete',
      tone: 'danger',
    }, () => this.facade.remove(action));
  }
}
