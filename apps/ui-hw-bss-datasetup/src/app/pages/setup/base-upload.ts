import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { UploadResult } from '../../core/models';
import { UploadResults } from '../../shared/upload-results';

/** "Bulk update base plans" drawer content (FR-13, DD-10): the file format, the file input and the per-row results. */
@Component({
  selector: 'app-base-upload',
  imports: [UploadResults],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <p style="margin: 0">Upload a CSV file to correct the base plans of many new plans at once.</p>
    <dl class="ro-list">
      <dt>Columns</dt><dd class="mono">plan_code, base_plan_code, base_plan_description</dd>
      <dt>Applies to</dt><dd>New plans of setup #{{ setupId() }}, from {{ start() }}</dd>
      <dt>Rows</dt><dd>Accepted rows are saved; unchanged rows are skipped; rows with an unknown or non-new plan, a missing value or a repeated plan are rejected with the reason.</dd>
    </dl>
    <label class="field"><span>CSV file</span>
      <input type="file" accept=".csv,text/csv" [disabled]="busy()" (change)="choose($event)">
    </label>
    @if (busy()) { <span class="small muted"><span class="spin" aria-hidden="true"></span> Processing…</span> }
    @if (result(); as r) {
      <h3 class="section-title">Results of {{ r.fileName }}</h3>
      <app-upload-results [result]="r" [key]="{ column: 'plan_code', label: 'Plan ID' }" />
    }
  `,
})
export class BaseUpload {
  readonly setupId = input.required<number>();
  readonly start = input.required<string>();
  readonly result = input<UploadResult | null>(null);
  readonly busy = input(false);
  readonly file = output<File>();

  protected choose(event: Event) {
    const field = event.target as HTMLInputElement;
    const file = field.files?.[0];
    field.value = '';
    if (file) this.file.emit(file);
  }
}
