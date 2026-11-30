import { ChangeDetectionStrategy, Component, Injectable, inject, signal } from '@angular/core';
import { Modal } from './modal';

export interface ConfirmRequest {
  heading: string;
  message: string;
  /** Label of the confirming button, e.g. "Delete record". */
  action: string;
  tone: 'danger' | 'primary';
}

/** One confirmation at a time for destructive and approval actions (N7). */
@Injectable({ providedIn: 'root' })
export class Confirmations {
  readonly pending = signal<(ConfirmRequest & { onConfirm: () => void }) | null>(null);

  ask(request: ConfirmRequest, onConfirm: () => void) { this.pending.set({ ...request, onConfirm }); }

  accept() {
    const pending = this.pending();
    this.pending.set(null);
    pending?.onConfirm();
  }

  dismiss() { this.pending.set(null); }
}

@Component({
  selector: 'app-confirm',
  imports: [Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (confirmations.pending(); as c) {
      <app-modal [heading]="c.heading" (closed)="confirmations.dismiss()">
        <p style="margin: 0">{{ c.message }}</p>
        <div footer>
          <button type="button" class="btn" (click)="confirmations.dismiss()">Cancel</button>
          <button type="button" class="btn" [class.danger]="c.tone === 'danger'" [class.primary]="c.tone === 'primary'" (click)="confirmations.accept()">{{ c.action }}</button>
        </div>
      </app-modal>
    }
  `,
})
export class ConfirmHost {
  protected readonly confirmations = inject(Confirmations);
}
