import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { UploadResult } from '../core/models';

/** FR-35 — every row of an upload with its result, downloadable as CSV. */
@Component({
  changeDetection: ChangeDetectionStrategy.OnPush,
  selector: 'app-upload-results',
  template: `
    <div class="stack">
      <div class="row">
        <span class="chip green">{{ result().accepted }} accepted</span>
        <span class="chip">{{ result().skipped }} skipped</span>
        <span class="chip red">{{ result().rejected }} rejected</span>
        <span class="spacer"></span>
        <button type="button" class="btn link small" (click)="download()">Download results</button>
      </div>
      <div class="table-wrap" style="max-height: 260px; overflow: auto">
        <table class="data">
          <thead><tr><th>Line</th>@if (key(); as k) { <th>{{ k.label }}</th> }<th>Result</th><th>Reason</th></tr></thead>
          <tbody>
            @for (r of result().rows; track r.line) {
              <tr><td>{{ r.line }}</td>@if (key(); as k) { <td class="mono" style="white-space: nowrap">{{ r.values[k.column] || '—' }}</td> }
                <td><span class="chip" [class]="'chip ' + tone(r.result)">{{ r.result }}</span></td><td>{{ r.reason || '—' }}</td></tr>
            }
          </tbody>
        </table>
      </div>
    </div>
  `,
})
export class UploadResults {
  readonly result = input.required<UploadResult>();
  /** A CSV column that names each row's record, shown after the line number (for example the plan ID). */
  readonly key = input<{ column: string; label: string } | null>(null);

  protected tone(r: string) { return { ACCEPTED: 'green', SKIPPED: 'grey', REJECTED: 'red' }[r] ?? ''; }

  protected download() {
    const quote = (s: string) => (/[",\n]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s);
    const k = this.key();
    const head = ['line', ...(k ? [k.column] : []), 'result', 'reason'].join(',');
    const lines = this.result().rows.map((r) => [String(r.line), ...(k ? [quote(r.values[k.column] ?? '')] : []), r.result, quote(r.reason ?? '')].join(','));
    const csv = [head, ...lines].join('\n');
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = `${this.result().fileName.replace(/\.csv$/i, '')}-results.csv`;
    a.click();
    URL.revokeObjectURL(url);
  }
}
