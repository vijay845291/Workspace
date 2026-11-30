import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { ConfigGroupKey } from '../../core/config-groups';
import { GroupTab } from './plan-year.facade';

/** Plan-year configuration screens with their row counts; a locked screen stays focusable and says why it is locked. */
@Component({
  selector: 'app-section-tabs',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <nav class="tabs" style="padding: 0 20px" aria-label="Configuration screens">
      @for (t of sections(); track t.key) {
        <button type="button" [class.active]="t.key === active()" [attr.aria-current]="t.key === active() ? 'true' : null"
                [attr.aria-disabled]="t.lockedReason ? 'true' : null" [attr.title]="t.lockedReason" (click)="choose(t)">
          {{ t.title }}
          @if (t.count !== null) { <span class="badge" style="background: var(--grey-bg); color: var(--muted)">{{ t.count }}</span> }
          @if (t.issues) {
            <span class="badge" [class.red]="t.issueTone === 'red'" aria-hidden="true">{{ t.issues }}</span>
            <span class="sr-only">, {{ t.issues }} issue(s) in the latest validation run</span>
          }
          @if (t.lockedReason; as reason) { <span class="sr-only">, locked: {{ reason }}</span> }
        </button>
      }
    </nav>
  `,
})
export class SectionTabs {
  readonly sections = input.required<GroupTab[]>();
  readonly active = input.required<ConfigGroupKey>();
  readonly chosen = output<ConfigGroupKey>();

  protected choose(t: GroupTab) {
    if (!t.lockedReason) this.chosen.emit(t.key);
  }
}
