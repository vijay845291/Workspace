import { Phase } from '../../core/models';

/** The tab where a rule's offending records are fixed. */
export function tabOfRule(ruleId: string): string {
  const area = ruleId.slice(0, 3);
  if (area === 'FND') return 'benefit-types-carriers';
  if (['BPL', 'PLN', 'NAM', 'REG', 'BAS'].includes(area)) return 'plans';
  return 'plan-year';
}

/** The tab where the work of a phase is done. */
export function tabOf(phase: Phase): string {
  return { P01: 'overview', P02: 'benefit-types-carriers', P03: 'plans', P04: 'plan-year', P05: 'review', P06: 'overview' }[phase];
}
