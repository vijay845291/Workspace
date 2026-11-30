import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { dialogFocus } from './focus';

/**
 * Right-hand drawer (480 px) for viewing and editing one record while the table and its selection stay visible
 * behind it. Escape, the close button and a click beside it close it; focus returns to the element that opened it.
 */
@Component({
  selector: 'app-side-drawer',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '(keydown)': 'trap($event)', '(keydown.escape)': 'escape($event)' },
  template: `
    <div class="scrim" (click)="closed.emit()"></div>
    <aside class="drawer" role="dialog" aria-modal="true" [attr.aria-labelledby]="titleId">
      <div class="drawer-head">
        <div class="stack tight">
          <h2 [id]="titleId">{{ heading() }}</h2>
          @if (subheading()) { <span class="small muted">{{ subheading() }}</span> }
        </div>
        <button type="button" class="icon-btn" aria-label="Close" (click)="closed.emit()">×</button>
      </div>
      <div class="drawer-body" data-body><ng-content /></div>
      <div class="drawer-foot"><ng-content select="[footer]" /></div>
    </aside>
  `,
})
export class SideDrawer {
  readonly heading = input.required<string>();
  readonly subheading = input('');
  readonly closed = output<void>();

  private static nextId = 1;
  protected readonly titleId = `drawer-title-${SideDrawer.nextId++}`;
  protected readonly trap = dialogFocus();

  protected escape(event: Event) {
    event.stopPropagation();
    this.closed.emit();
  }
}
