import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

/** red = blocking work; amber = decisions waiting or warnings; blue = information; muted = nothing to do. */
export type TileTone = 'red' | 'amber' | 'blue' | 'muted' | '';

export interface SummaryTile { id: string; label: string; count: number; sub: string; tone: TileTone; }

/** Clickable count tiles; the chosen one is pressed (aria-pressed). Clicking it again emits it again; the owner decides. */
@Component({
  selector: 'app-summary-tiles',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="tiles" role="group" [attr.aria-label]="label()">
      @for (t of tiles(); track t.id) {
        <button type="button" [class]="'sum-tile ' + t.tone" [attr.aria-pressed]="chosen() === t.id" (click)="picked.emit(t.id)">
          <span class="t-label">{{ t.label }}</span>
          <span class="t-n">{{ t.count.toLocaleString('en-US') }}</span>
          <span class="t-sub">{{ t.sub }}</span>
        </button>
      }
    </div>
  `,
})
export class SummaryTiles {
  readonly tiles = input.required<readonly SummaryTile[]>();
  readonly chosen = input<string | null>(null);
  /** Accessible name of the group. */
  readonly label = input.required<string>();
  readonly picked = output<string>();
}
