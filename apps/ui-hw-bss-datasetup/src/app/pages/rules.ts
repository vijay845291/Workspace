import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Crumbs } from '../shared/crumbs';
import { Rule, Severity, Stage } from '../core/models';
import { Session } from '../core/session';
import { CheckList } from '../shared/check-list';
import { Confirmations } from '../shared/confirm';
import { Modal } from '../shared/modal';
import { DayPipe } from '../shared/pipes';
import { RuleForm, RulesFacade } from './rules.facade';
import { areaLabel } from './setup/validation-labels';

const STAGES: { code: Stage; label: string }[] = [
  { code: 'LOAD', label: 'BPL intake' }, { code: 'P02', label: 'Phase 02' }, { code: 'P03', label: 'Phase 03' },
  { code: 'P04', label: 'Phase 04' }, { code: 'P05', label: 'Full validation' }, { code: 'P06', label: 'After activation' },
  { code: 'NIGHTLY', label: 'Nightly' },
];
const PARAMETERS = ':id :exchange :q :prev_q :cohort :s :s1 :prior_s :pyend :confirmed :renamed';
const SEVERITY_TONE: Record<Severity, string> = { BLOCKING: 'red', WARNING: 'amber', INFO: 'blue' };
const STATUS: Record<Rule['status'], { label: string; tone: string }> = {
  DRAFT: { label: 'Waiting approval', tone: 'amber' },
  APPROVED: { label: 'Live', tone: 'green' },
  RETIRED: { label: 'Retired', tone: 'grey' },
};

type Editor = RuleForm & { isNew: boolean; kind: Rule['kind'] };

/** FR-42 — the rule library: every rule as data, versioned, approved by a second Admin, testable against any setup. */
@Component({
  selector: 'app-rules',
  imports: [FormsModule, Modal, CheckList, DayPipe, Crumbs],
  providers: [RulesFacade],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `pre.sql { margin: 0; padding: 12px 14px; background: var(--surface-2); border: 1px solid var(--border-soft); border-radius: 10px;
            font: 12px/1.5 ui-monospace, Consolas, monospace; white-space: pre-wrap; color: var(--text-2); max-height: 320px; overflow: auto; }
          textarea.sql { font: 12px/1.5 ui-monospace, Consolas, monospace; min-height: 220px; }`,
  template: `
    <main class="page">
      <div class="row between">
        <div class="stack tight">
          <app-crumbs title="Validation rule library" />
          <span class="muted">Every validation rule, as data. A change is a new version that another Admin approves before it runs.</span>
        </div>
        @if (session.can('rule:write')) { <button type="button" class="btn primary" (click)="newRule()">New rule</button> }
      </div>

      <div class="split">
        <section class="card main">
          <div class="card-bar">
            <input class="input" style="width: 240px" type="search" placeholder="Search ID or title" aria-label="Search rules"
                   [ngModel]="facade.query()" (ngModelChange)="facade.query.set($event)">
            <select class="select" style="width: 160px" aria-label="Area" [ngModel]="facade.area()" (ngModelChange)="facade.area.set($event)">
              <option value="">All areas</option>
              @for (a of facade.areas(); track a) { <option [value]="a">{{ areaLabel(a) }}</option> }
            </select>
            <select class="select" style="width: 160px" aria-label="Status" [ngModel]="facade.status()" (ngModelChange)="facade.status.set($event)">
              <option value="">Any status</option><option value="DRAFT">Waiting approval</option><option value="APPROVED">Live</option><option value="RETIRED">Retired</option>
            </select>
            <span class="spacer"></span><span class="small muted">{{ facade.filtered().length }} rules</span>
          </div>
          <div class="table-wrap">
            <table class="data">
              <thead><tr><th>Rule</th><th>Area</th><th>Severity</th><th>Runs in</th><th>Kind</th><th>Status</th></tr></thead>
              <tbody>
                @for (v of facade.filtered(); track v.rule.ruleId) {
                  <tr [class.selected]="facade.picked()?.rule?.ruleId === v.rule.ruleId" style="cursor: pointer" (click)="facade.pick(v)">
                    <td><button type="button" class="btn link strong" (click)="facade.pick(v)">{{ v.rule.ruleId }}</button><span class="sub">{{ v.rule.title }}</span></td>
                    <td>{{ areaLabel(v.rule.area) }}</td>
                    <td><span class="chip" [class]="'chip ' + SEVERITY_TONE[v.rule.severity]">{{ v.rule.severity.toLowerCase() }}</span></td>
                    <td class="small">{{ stageList(v.rule.stages) }}</td>
                    <td class="small">{{ v.rule.kind === 'SQL' ? 'SQL' : 'Built in' }}</td>
                    <td>
                      <span class="chip" [class]="'chip ' + STATUS[v.rule.status].tone">{{ STATUS[v.rule.status].label }}</span>
                      <span class="sub">v{{ v.rule.version }}@if (v.liveVersion && v.liveVersion !== v.rule.version) { · live v{{ v.liveVersion }} }</span>
                    </td>
                  </tr>
                } @empty { <tr><td colspan="6" class="empty">No rules match.</td></tr> }
              </tbody>
            </table>
          </div>
        </section>

        <aside class="side">
          @if (facade.picked(); as v) {
            <section class="card pad">
              <div class="row between top">
                <div class="stack tight"><h2>{{ v.rule.ruleId }}</h2><span>{{ v.rule.title }}</span></div>
                <span class="chip" [class]="'chip ' + STATUS[v.rule.status].tone">{{ STATUS[v.rule.status].label }} v{{ v.rule.version }}</span>
              </div>
              @if (v.rule.fix) { <span class="small muted">How to fix: {{ v.rule.fix }}</span> }
              <span class="small">Runs in: {{ stageList(v.rule.stages) }} · {{ v.rule.severity.toLowerCase() }}</span>
              @if (v.rule.kind === 'SQL') { <pre class="sql">{{ v.rule.sql }}</pre> }
              @else { <div class="notice info">Built-in rule: its logic is in the service code; title, severity and stages can be changed here.</div> }
              <span class="small muted">Version {{ v.rule.version }} by {{ v.rule.createdBy }} on {{ v.rule.createdAt | day }}@if (v.rule.approvedBy) { · approved by {{ v.rule.approvedBy }} }</span>
              @if (session.can('rule:write')) {
                <div class="row">
                  @if (v.rule.status === 'DRAFT' && session.can('rule:approve')) {
                    <button type="button" class="btn primary sm" [disabled]="facade.isAuthor(v.rule)" (click)="approve(v.rule)">Approve v{{ v.rule.version }}</button>
                  }
                  @if (v.rule.status !== 'DRAFT') { <button type="button" class="btn sm" (click)="edit(v.rule)">Change</button> }
                  @if (v.rule.status !== 'RETIRED') { <button type="button" class="btn sm danger" (click)="retire(v.rule)">Retire</button> }
                </div>
                @if (v.rule.status === 'DRAFT' && facade.isAuthor(v.rule)) {
                  <span class="small muted">You wrote this version; another Admin approves it.</span>
                }
                <div class="row">
                  <select class="select" style="flex: 1" aria-label="Setup to test against" [ngModel]="facade.testSetup()" (ngModelChange)="facade.testSetup.set($event)">
                    @for (s of facade.testTargets(); track s.id) { <option [ngValue]="s.id">#{{ s.id }} {{ s.exchange }} {{ s.quarter }} {{ s.planYear }}</option> }
                  </select>
                  <button type="button" class="btn sm" [disabled]="!facade.testSetup()" (click)="facade.testSaved(v.rule)">Test-run</button>
                </div>
                @if (facade.testResult(); as t) { <app-check-list [checks]="[t]" /> }
              }
              <h3>Versions</h3>
              <ul class="stack" style="list-style: none; margin: 0; padding: 0">
                @for (x of facade.versions(); track x.version) {
                  <li class="small">v{{ x.version }} · {{ STATUS[x.status].label }} · {{ x.createdBy }} {{ x.createdAt | day }}@if (x.approvedBy) { · approved by {{ x.approvedBy }} }</li>
                }
              </ul>
            </section>
          } @else {
            <section class="card pad"><h2>Rule details</h2><span class="muted">Choose a rule to see its SQL, versions and test it against a setup.</span></section>
          }
        </aside>
      </div>
    </main>

    @if (editor(); as e) {
      <app-modal [heading]="e.isNew ? 'New rule' : 'Change ' + e.ruleId" [wide]="true" (closed)="editor.set(null)">
        <div class="form-grid">
          <label class="field"><span>Rule ID</span><input class="input" [(ngModel)]="e.ruleId" [readonly]="!e.isNew" placeholder="BUN-09"></label>
          <label class="field"><span>Area</span><input class="input" [(ngModel)]="e.area" placeholder="BUNDLES"></label>
          <label class="field"><span>Severity</span>
            <select class="select" [(ngModel)]="e.severity"><option value="BLOCKING">Blocking</option><option value="WARNING">Warning</option><option value="INFO">Information</option></select>
          </label>
        </div>
        <label class="field"><span>Title</span><input class="input" [(ngModel)]="e.title"></label>
        <label class="field"><span>How to fix</span><input class="input" [(ngModel)]="e.fix"></label>
        <div class="row">
          @for (s of stages; track s.code) {
            <label class="check"><input type="checkbox" [checked]="e.stages.includes(s.code)" (change)="toggleStage(e, s.code)"> {{ s.label }}</label>
          }
        </div>
        @if (e.kind === 'SQL') {
          <label class="field"><span>SQL — return the rows that break the rule</span>
            <textarea class="textarea sql" [(ngModel)]="e.sql" spellcheck="false"></textarea>
            <span class="hint">One SELECT, read only. Parameters: {{ parameters }}</span>
          </label>
          <div class="row">
            <select class="select" style="width: 260px" aria-label="Setup to test against" [ngModel]="facade.testSetup()" (ngModelChange)="facade.testSetup.set($event)">
              @for (s of facade.testTargets(); track s.id) { <option [ngValue]="s.id">#{{ s.id }} {{ s.exchange }} {{ s.quarter }} {{ s.planYear }}</option> }
            </select>
            <button type="button" class="btn sm" [disabled]="!facade.testSetup() || !e.sql" (click)="testDraft(e)">Test against setup</button>
          </div>
          @if (facade.testResult(); as t) { <app-check-list [checks]="[t]" /> }
        }
        <div footer>
          <button type="button" class="btn" (click)="editor.set(null)">Cancel</button>
          <button type="button" class="btn primary" [disabled]="!e.ruleId || !e.title || !e.stages.length" (click)="save(e)">Save as draft</button>
        </div>
      </app-modal>
    }
  `,
})
export class Rules {
  protected readonly facade = inject(RulesFacade);
  protected readonly session = inject(Session);
  private readonly confirmations = inject(Confirmations);
  protected readonly stages = STAGES;
  protected readonly areaLabel = areaLabel;
  protected readonly parameters = PARAMETERS;
  protected readonly SEVERITY_TONE = SEVERITY_TONE;
  protected readonly STATUS = STATUS;
  protected readonly editor = signal<Editor | null>(null);

  protected newRule() {
    this.facade.testResult.set(null);
    this.editor.set({ isNew: true, kind: 'SQL', ruleId: '', area: '', title: '', fix: '', severity: 'BLOCKING', stages: ['P04'], sql: 'SELECT ...', owner: '' });
  }

  protected edit(r: Rule) {
    this.facade.testResult.set(null);
    this.editor.set({ isNew: false, kind: r.kind, ruleId: r.ruleId, area: r.area, title: r.title, fix: r.fix ?? '', severity: r.severity,
      stages: [...r.stages], sql: r.sql ?? '', owner: r.owner ?? '' });
  }

  protected toggleStage(e: Editor, s: Stage) {
    e.stages = e.stages.includes(s) ? e.stages.filter((x) => x !== s) : [...e.stages, s];
  }

  protected save(e: Editor) {
    const form: RuleForm = { ruleId: e.ruleId, area: e.area, title: e.title, fix: e.fix, severity: e.severity, stages: e.stages, sql: e.sql, owner: e.owner };
    this.facade.save(form, e.isNew, () => this.editor.set(null));
  }

  protected testDraft(e: Editor) {
    this.facade.testDraft({ ruleId: e.ruleId || 'TST-00', area: e.area || 'TEST', title: e.title || 'Test', fix: e.fix, severity: e.severity,
      stages: e.stages.length ? e.stages : ['P04'], sql: e.sql, owner: '' });
  }

  protected approve(r: Rule) {
    this.confirmations.ask({
      heading: `Approve ${r.ruleId} v${r.version}`,
      message: 'The new version goes live and runs in every stage it lists from the next validation run.',
      action: 'Approve',
      tone: 'primary',
    }, () => this.facade.approve(r));
  }

  protected retire(r: Rule) {
    this.confirmations.ask({
      heading: `Retire ${r.ruleId}`,
      message: 'The rule stops running in every stage. Its versions stay in the history.',
      action: 'Retire',
      tone: 'danger',
    }, () => this.facade.retire(r));
  }

  protected stageList(stages: Stage[]) {
    return STAGES.filter((s) => stages.includes(s.code)).map((s) => s.label).join(', ');
  }
}
