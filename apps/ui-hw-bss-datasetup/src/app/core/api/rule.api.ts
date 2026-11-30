import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { CheckResult, Rule, RuleChange, RuleDefinition, RuleTestRun, ValidationRule } from '../models';
import { URLS } from './url-constants';

/** The validation rule library, /setup/validation-rules (FR-42). */
@Injectable({ providedIn: 'root' })
export class RuleApi {
  private readonly http = inject(HttpClient);

  list() { return this.http.get<ValidationRule[]>(URLS.validationRules.root); }
  /** The rule with every version, newest first. */
  withVersions(ruleId: string) { return this.http.get<ValidationRule>(URLS.validationRules.byId(ruleId)); }
  create(body: RuleDefinition) { return this.http.post<Rule>(URLS.validationRules.root, body); }
  /** Changed definition fields write a new DRAFT version; a status approves or retires the rule. */
  change(ruleId: string, body: RuleChange) { return this.http.patch<Rule>(URLS.validationRules.byId(ruleId), body); }
  testRun(body: RuleTestRun) { return this.http.post<CheckResult>(URLS.validationRules.testRuns, body); }
}
