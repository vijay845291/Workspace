import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { OfferingStatus } from '../core/models';

export const OFFERING_STATUS: Record<OfferingStatus, { label: string; tone: 'live' | 'setup' | 'none' }> = {
  LIVE: { label: 'Live', tone: 'live' },
  IN_SETUP: { label: 'Setup in progress', tone: 'setup' },
  NOT_SET_UP: { label: 'Not set up', tone: 'none' },
};

/** Status chip of an exchange and quarter in a plan year: Live, Setup in progress or Not set up (FR-46). */
@Component({
  selector: 'app-offering-status',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    span { display: inline-flex; align-items: center; gap: 6px; font-size: 12px; font-weight: 600; border-radius: 4px; padding: 2px 8px; border: 1px solid; white-space: nowrap; }
    span::before { content: ''; width: 7px; height: 7px; border-radius: 50%; background: currentColor; }
    .live { color: var(--ro-live); background: var(--ro-live-soft); border-color: var(--ro-live-line); }
    .setup { color: var(--ro-setup); background: var(--ro-setup-soft); border-color: var(--ro-setup-line); }
    .none { color: var(--ro-none); background: var(--ro-none-soft); border-color: var(--ro-none-line); }
  `,
  template: `<span [class]="view().tone">{{ view().label }}</span>`,
})
export class OfferingStatusChip {
  readonly status = input.required<OfferingStatus>();
  protected readonly view = computed(() => OFFERING_STATUS[this.status()]);
}
