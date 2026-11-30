import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { dialogFocus } from './focus';

/** Dialog shell: header with title, projected body and footer. Escape closes it; focus returns to its opener. */
@Component({
  changeDetection: ChangeDetectionStrategy.OnPush,
  selector: 'app-modal',
  host: { '(keydown)': 'trap($event)', '(keydown.escape)': 'escape($event)' },
  template: `
    <div class="overlay" (click)="closed.emit()">
      <div class="dialog" [class.wide]="wide()" role="dialog" aria-modal="true" [attr.aria-label]="heading()" (click)="$event.stopPropagation()">
        <div class="dialog-head">
          <h2>{{ heading() }}</h2>
          <button type="button" class="icon-btn" aria-label="Close" (click)="closed.emit()">×</button>
        </div>
        <div class="dialog-body" data-body><ng-content /></div>
        <div class="dialog-foot"><ng-content select="[footer]" /></div>
      </div>
    </div>
  `,
})
export class Modal {
  readonly heading = input.required<string>();
  readonly wide = input(false);
  readonly closed = output<void>();
  protected readonly trap = dialogFocus();

  protected escape(event: Event) {
    event.stopPropagation();
    this.closed.emit();
  }
}
