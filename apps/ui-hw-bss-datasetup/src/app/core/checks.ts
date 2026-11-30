import { CheckResult, Report } from './models';

/** One answer of GET …/reports/checks, with the time it arrived in the browser. */
export interface CheckRun { report: Report; at: Date; }

/** The checks of one phase as the blocker panel and the Complete button see them. */
export type ChecksState =
  | { state: 'idle' }
  | { state: 'running'; last: CheckRun | null }
  | { state: 'ready'; run: CheckRun }
  | { state: 'failed' };

export const NOT_CHECKED: ChecksState = { state: 'idle' };

/** The latest answer, also while a new run is on its way. */
export function lastRun(s: ChecksState): CheckRun | null {
  return s.state === 'ready' ? s.run : s.state === 'running' ? s.last : null;
}

/** Checks that stop the phase: a failing blocking rule, or a rule that could not run (FR-21). */
export const isBlocking = (c: CheckResult) => c.result === 'ERROR' || (c.severity === 'BLOCKING' && c.result === 'FAIL');
export const isWarning = (c: CheckResult) => !isBlocking(c) && (c.result === 'WARN' || c.result === 'FAIL');

export const blockingOf = (r: Report) => r.checks.filter(isBlocking);

/** Distinct values of one key of a check's rows, for example the plans a rule names (`planCode`). */
export function rowValues(c: CheckResult, key: 'planCode' | 'bplCarrier'): string[] {
  return [...new Set(c.rows.map((r) => r[key]).filter((v): v is string => typeof v === 'string' && v.length > 0))];
}
