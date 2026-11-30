import { ChangeDetectionStrategy, Component, computed, input, signal } from '@angular/core';
import { JsonPipe } from '@angular/common';
import { CheckResult } from '../core/models';

/** Check results with offending rows, failures first (used by exit checks, validation and reconciliation). */
@Component({
  changeDetection: ChangeDetectionStrategy.OnPush,
  selector: 'app-check-list',
  imports: [JsonPipe],
  template: `
    <ul class="stack" style="list-style: none; margin: 0; padding: 0">
      @for (c of sorted(); track c.checkId) {
        <li class="inset stack tight">
          <div class="row top" style="flex-wrap: nowrap">
            <span class="tag" [class]="'tag ' + tone(c)">{{ c.checkId }}</span>
            <div class="stack tight" style="min-width: 0; flex: 1">
              <span class="strong">{{ c.description }}</span>
              <span class="small muted">
                {{ label(c) }}@if (c.rowCount) { · {{ c.rowCount }} record{{ c.rowCount === 1 ? '' : 's' }} }
                @if (c.fix && c.result !== 'PASS') { · {{ c.fix }} }
              </span>
              @if (c.rows.length) {
                <button type="button" class="btn link small" style="align-self: flex-start" (click)="toggle(c.checkId)">{{ open().has(c.checkId) ? 'Hide' : 'Show' }} {{ c.rows.length }} row{{ c.rows.length === 1 ? '' : 's' }}</button>
              }
            </div>
          </div>
          @if (open().has(c.checkId)) {
            <div class="table-wrap">
              <table class="data">
                <thead><tr>@for (k of keys(c); track k) { <th>{{ k }}</th> }</tr></thead>
                <tbody>
                  @for (r of c.rows; track $index) {
                    <tr>@for (k of keys(c); track k) { <td>{{ show(r[k]) }}</td> }</tr>
                  }
                </tbody>
              </table>
            </div>
          }
          @if (c.expected !== null && c.expected !== undefined && c.result !== 'PASS') {
            <span class="small muted">Expected {{ c.expected | json }} · actual {{ c.actual | json }}</span>
          }
        </li>
      } @empty {
        <li class="empty">No checks to show.</li>
      }
    </ul>
  `,
})
export class CheckList {
  readonly checks = input.required<CheckResult[]>();
  readonly onlyProblems = input(false);
  protected readonly open = signal(new Set<string>());

  protected readonly sorted = computed(() => {
    const order = { ERROR: 0, FAIL: 1, WARN: 2, INFO: 3, NOT_RUN: 4, PASS: 5 } as const;
    return this.checks()
      .filter((c) => !this.onlyProblems() || ['FAIL', 'WARN', 'ERROR'].includes(c.result))
      .slice()
      .sort((a, b) => order[a.result] - order[b.result] || a.checkId.localeCompare(b.checkId));
  });

  protected tone(c: CheckResult) {
    return { FAIL: 'red', ERROR: 'red', WARN: 'amber', INFO: 'blue', PASS: 'green', NOT_RUN: '' }[c.result];
  }

  protected label(c: CheckResult) {
    return { FAIL: 'Blocking', ERROR: 'Rule error', WARN: 'Warning', INFO: 'Information', PASS: 'Passed', NOT_RUN: 'Not run' }[c.result];
  }

  protected keys(c: CheckResult) {
    return Object.keys(c.rows[0] ?? {});
  }

  protected show(v: unknown) {
    return Array.isArray(v) ? v.join(', ') : v === null || v === undefined ? '—' : String(v);
  }

  protected toggle(id: string) {
    this.open.update((s) => {
      const next = new Set(s);
      next.has(id) ? next.delete(id) : next.add(id);
      return next;
    });
  }
}
