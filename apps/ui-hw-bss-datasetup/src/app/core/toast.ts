import { ChangeDetectionStrategy, Component, Injectable, inject, signal } from '@angular/core';

export interface Toast { id: number; kind: 'success' | 'error' | 'info'; title: string; detail?: string; }

@Injectable({ providedIn: 'root' })
export class Toasts {
  readonly items = signal<Toast[]>([]);
  private next = 1;

  success(title: string, detail?: string) { this.push({ kind: 'success', title, detail }); }
  error(title: string, detail?: string) { this.push({ kind: 'error', title, detail }); }
  info(title: string, detail?: string) { this.push({ kind: 'info', title, detail }); }

  dismiss(id: number) { this.items.update((list) => list.filter((t) => t.id !== id)); }

  private push(t: Omit<Toast, 'id'>) {
    const id = this.next++;
    this.items.update((list) => [...list, { ...t, id }]);
    setTimeout(() => this.dismiss(id), t.kind === 'error' ? 8000 : 4000);
  }
}

@Component({
  changeDetection: ChangeDetectionStrategy.OnPush,
  selector: 'app-toasts',
  template: `
    <div class="toasts" aria-live="polite">
      @for (t of toasts.items(); track t.id) {
        <div class="toast" [class]="'toast toast-' + t.kind" role="status">
          <div class="toast-body">
            <strong>{{ t.title }}</strong>
            @if (t.detail) { <span>{{ t.detail }}</span> }
          </div>
          <button type="button" class="icon-btn" aria-label="Dismiss" (click)="toasts.dismiss(t.id)">×</button>
        </div>
      }
    </div>
  `,
})
export class ToastHost {
  protected readonly toasts = inject(Toasts);
}
