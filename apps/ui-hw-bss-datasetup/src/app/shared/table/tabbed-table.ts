import { ChangeDetectionStrategy, Component, ElementRef, computed, inject, input, output } from '@angular/core';
import { DataGrid } from './data-grid';
import { GridColumn, GridRow, GridTab } from './table.model';

/**
 * Tabs with counts over one read-only data grid. When the data cannot be shown (`blockedMessage`, for example
 * a quarter that is not live) the tab panel shows that message instead of a table.
 */
@Component({
  selector: 'app-tabbed-table',
  imports: [DataGrid],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host { display: block; }
    [role='tablist'] { display: flex; justify-content: center; gap: 6px; border-bottom: 1px solid var(--ro-line); margin: 0 0 18px; overflow-x: auto; }
    [role='tab'] { background: none; border: none; padding: 14px 18px 12px; font: inherit; color: var(--ro-muted); cursor: pointer; border-bottom: 2px solid transparent; margin-bottom: -1px; white-space: nowrap; }
    [role='tab'][aria-selected='true'] { color: var(--text); font-weight: 600; border-bottom-color: var(--ro-primary); }
    [role='tab']:hover:not([aria-selected='true']) { color: var(--text); }
    [role='tab']:focus-visible { outline: 2px solid var(--ro-primary); outline-offset: -2px; }
    .n { color: var(--ro-muted); font-weight: 400; margin-left: 4px; }
    .state { text-align: center; padding: 48px 0; color: var(--ro-muted); }
    .state svg { display: block; margin: 0 auto 12px; }
  `,
  template: `
    <div role="tablist" [attr.aria-label]="label()" (keydown)="arrowKeys($event)">
      @for (t of tabs(); track t.id) {
        <button type="button" role="tab" [id]="tabId(t.id)" [attr.aria-selected]="t.id === active()" [attr.aria-controls]="panelId"
                [tabIndex]="t.id === active() ? 0 : -1" (click)="tabChange.emit(t.id)">
          {{ t.label }}@if (t.count !== null) { <span class="n">{{ t.count }}</span> }
        </button>
      }
    </div>
    <div role="tabpanel" [id]="panelId" [attr.aria-labelledby]="tabId(active())">
      @if (blockedMessage(); as message) {
        <div class="state">
          <svg width="120" height="80" viewBox="0 0 120 80" fill="none" stroke="#c5cdd8" stroke-width="2" aria-hidden="true"><rect x="38" y="8" width="44" height="54" rx="3"/><path d="M60 62v12M48 74h24M46 22h28M46 32h28M46 42h18"/></svg>
          {{ message }}
        </div>
      } @else if (loading()) {
        <div class="state" role="status">Loading…</div>
      } @else {
        <app-data-grid [columns]="columns()" [rows]="rows()" [caption]="activeLabel()" [emptyText]="emptyText()"
                       [stateKey]="stateKey() + '|' + active()" [outsideFilter]="outsideFilter()" (clearedAll)="clearedAll.emit()" />
      }
    </div>
  `,
})
export class TabbedTable {
  /** Accessible name of the tab list. */
  readonly label = input.required<string>();
  readonly tabs = input.required<readonly GridTab[]>();
  readonly active = input.required<string>();
  readonly columns = input.required<readonly GridColumn[]>();
  readonly rows = input.required<readonly GridRow[]>();
  readonly blockedMessage = input<string | null>(null);
  readonly loading = input(false);
  readonly emptyText = input('No records.');
  /** Grid state starts over when this or the tab changes. */
  readonly stateKey = input('');
  readonly outsideFilter = input(false);
  readonly tabChange = output<string>();
  readonly clearedAll = output<void>();

  private static nextId = 1;
  private readonly uid = TabbedTable.nextId++;
  protected readonly panelId = `tabbed-table-${this.uid}-panel`;
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  protected readonly activeLabel = computed(() => this.tabs().find((t) => t.id === this.active())?.label ?? '');

  protected tabId(id: string) { return `tabbed-table-${this.uid}-${id}`; }

  /** WAI-ARIA tabs: Left and Right move between tabs, Home and End go to the first and last. */
  protected arrowKeys(event: KeyboardEvent) {
    const ids = this.tabs().map((t) => t.id);
    const at = ids.indexOf(this.active());
    const moves: Partial<Record<string, number>> = { ArrowRight: at + 1, ArrowLeft: at - 1, Home: 0, End: ids.length - 1 };
    const next = moves[event.key];
    if (next === undefined) return;
    event.preventDefault();
    const id = ids[(next + ids.length) % ids.length];
    this.tabChange.emit(id);
    setTimeout(() => this.host.nativeElement.querySelector<HTMLElement>(`#${this.tabId(id)}`)?.focus());
  }
}
