import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { AuditEntry } from '../core/models';
import { DayPipe } from './pipes';

/** FR-36 — audit rows with old and new values side by side. */
@Component({
  changeDetection: ChangeDetectionStrategy.OnPush,
  selector: 'app-audit-table',
  imports: [DayPipe],
  styles: `pre { margin: 0; white-space: pre-wrap; word-break: break-word; font: 12px/1.4 ui-monospace, Consolas, monospace; color: var(--text-2); max-width: 380px; }`,
  template: `
    <div class="table-wrap">
      <table class="data">
        <thead><tr><th>When</th><th>Who</th><th>Action</th><th>Record</th><th>Old value</th><th>New value</th></tr></thead>
        <tbody>
          @for (e of entries(); track e.id) {
            <tr>
              <td style="white-space: nowrap">{{ e.actedAt | day }}</td>
              <td>{{ e.actor }}<span class="sub">{{ e.actorRole }}</span></td>
              <td><span class="chip" [class]="'chip ' + tone(e.action)">{{ e.action }}</span></td>
              <td>{{ e.table }}<span class="sub">{{ e.key }}@if (showSetup() && e.setupId) { · setup #{{ e.setupId }} }</span></td>
              <td><pre>{{ json(e.oldValue) }}</pre></td>
              <td><pre>{{ json(e.newValue) }}</pre></td>
            </tr>
          } @empty { <tr><td colspan="6" class="empty">No history yet.</td></tr> }
        </tbody>
      </table>
    </div>
  `,
})
export class AuditTable {
  readonly entries = input.required<AuditEntry[]>();
  readonly showSetup = input(false);

  protected tone(a: AuditEntry['action']) {
    return { CREATE: 'green', UPDATE: 'blue', DELETE: 'red', STATUS: 'violet', PHASE: 'violet', UPLOAD: 'amber' }[a];
  }

  protected json(v: unknown) {
    if (v === null || v === undefined) return '—';
    const text = JSON.stringify(v, null, 1);
    return text.length > 600 ? text.slice(0, 600) + ' …' : text;
  }
}
