import { Injectable, computed, inject, signal } from '@angular/core';
import { RuleApi } from '../core/api/rule.api';
import { SetupApi } from '../core/api/setup.api';
import { calls } from '../core/calls';
import { CheckResult, Rule, RuleChange, RuleDefinition, Setup, Severity, Stage, ValidationRule } from '../core/models';
import { Session } from '../core/session';
import { Toasts } from '../core/toast';

const TEST_TARGET_LIST_SIZE = 100;

/** The rule editor's values; empty text means "not set". */
export interface RuleForm { ruleId: string; area: string; title: string; fix: string; severity: Severity; stages: Stage[]; sql: string; owner: string; }

/** The rule library (FR-42): rules as data, versioned, approved by a second Admin, testable against a loaded setup. */
@Injectable()
export class RulesFacade {
  private readonly ruleApi = inject(RuleApi);
  private readonly setupApi = inject(SetupApi);
  private readonly session = inject(Session);
  private readonly toasts = inject(Toasts);
  private readonly call = calls();

  readonly all = signal<ValidationRule[]>([]);
  /** Setups with loaded BPL data, the only ones a rule can be tested against. */
  readonly testTargets = signal<Setup[]>([]);
  readonly testSetup = signal<number | null>(null);
  readonly picked = signal<ValidationRule | null>(null);
  readonly versions = signal<Rule[]>([]);
  readonly testResult = signal<CheckResult | null>(null);
  readonly query = signal('');
  readonly area = signal('');
  readonly status = signal('');

  readonly areas = computed(() => [...new Set(this.all().map((v) => v.rule.area))].sort());
  readonly filtered = computed(() => {
    const q = this.query().trim().toLowerCase();
    const area = this.area();
    const status = this.status();
    return this.all().filter((v) => (!q || v.rule.ruleId.toLowerCase().includes(q) || v.rule.title.toLowerCase().includes(q))
      && (!area || v.rule.area === area) && (!status || v.rule.status === status));
  });

  constructor() {
    this.load();
    this.call(this.setupApi.list({ size: TEST_TARGET_LIST_SIZE }), (p) => {
      const loaded = p.content.filter((s) => s.bplPulledAt);
      this.testTargets.set(loaded);
      this.testSetup.set(loaded[0]?.id ?? null);
    });
  }

  /** Four-eyes: the author of a draft cannot approve it. */
  isAuthor(rule: Rule) { return rule.createdBy === this.session.user().id; }

  pick(view: ValidationRule) {
    this.picked.set(view);
    this.testResult.set(null);
    this.call(this.ruleApi.withVersions(view.rule.ruleId), (x) => this.versions.set(x.versions ?? []));
  }

  /** A new rule is created whole; a change sends only the fields that differ from the latest version (PATCH). */
  save(form: RuleForm, isNew: boolean, then: () => void) {
    const definition = toDefinition({ ...form, ruleId: form.ruleId.trim().toUpperCase() });
    const latest = this.picked()?.rule;
    const changes = latest ? changedFields(latest, definition) : definition;
    if (!isNew && !Object.keys(changes).length) {
      this.toasts.info('Nothing changed', 'The rule is the same as its latest version.');
      return;
    }
    const request = isNew ? this.ruleApi.create(definition) : this.ruleApi.change(definition.ruleId, changes);
    this.call(request, (r) => {
      this.toasts.success(`${r.ruleId} v${r.version} saved as draft`, 'Another Admin approves it before it runs.');
      this.load(r.ruleId);
      then();
    });
  }

  approve(rule: Rule) {
    this.call(this.ruleApi.change(rule.ruleId, { status: 'APPROVED' }), (x) => { this.toasts.success(`${x.ruleId} v${x.version} is live`); this.load(x.ruleId); });
  }

  retire(rule: Rule) {
    this.call(this.ruleApi.change(rule.ruleId, { status: 'RETIRED' }), (x) => { this.toasts.success(`${x.ruleId} retired`); this.load(x.ruleId); });
  }

  testSaved(rule: Rule) {
    const setupId = this.testSetup();
    if (setupId) this.call(this.ruleApi.testRun({ setupId: setupId, ruleId: rule.ruleId }), (t) => this.testResult.set(t));
  }

  testDraft(form: RuleForm) {
    const setupId = this.testSetup();
    if (setupId) this.call(this.ruleApi.testRun({ setupId: setupId, draft: toDefinition(form) }), (t) => this.testResult.set(t));
  }

  private load(keep?: string) {
    this.call(this.ruleApi.list(), (list) => {
      this.all.set(list);
      const again = keep && list.find((v) => v.rule.ruleId === keep);
      if (again) this.pick(again);
    });
  }
}

/** Adapter: editor values as a rule definition; empty optional texts are left out. */
function toDefinition(form: RuleForm): RuleDefinition {
  const optional = (value: string) => (value.trim() ? value : undefined);
  return {
    ruleId: form.ruleId, area: form.area, title: form.title, severity: form.severity, stages: form.stages,
    fix: optional(form.fix), sql: optional(form.sql), owner: optional(form.owner),
  };
}

/** The definition fields that differ from the rule's latest version. */
function changedFields(latest: Rule, next: RuleDefinition): RuleChange {
  const changes: Partial<Omit<RuleDefinition, 'ruleId'>> = {};
  if (next.area !== latest.area) changes.area = next.area;
  if (next.title !== latest.title) changes.title = next.title;
  if (next.severity !== latest.severity) changes.severity = next.severity;
  if (next.stages.join() !== latest.stages.join()) changes.stages = next.stages;
  if ((next.fix ?? '') !== (latest.fix ?? '')) changes.fix = next.fix ?? '';
  if ((next.sql ?? '') !== (latest.sql ?? '')) changes.sql = next.sql ?? '';
  if ((next.owner ?? '') !== (latest.owner ?? '')) changes.owner = next.owner ?? '';
  return changes;
}
