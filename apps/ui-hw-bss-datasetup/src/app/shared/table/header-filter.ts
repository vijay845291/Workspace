import { ChangeDetectionStrategy, Component, ElementRef, afterNextRender, computed, inject, input, output, signal } from '@angular/core';
import { ColumnFilter, FilterKind } from './table.model';

const WIDTH = 250;
const EDGE = 12;
/** A value list longer than this gets a search box. */
const SEARCH_FROM = 8;

/**
 * Popover of one column-header filter: "contains" text, or a checkbox list of the column's values
 * (select all, clear, search when long). Closes on Escape (focus returns to the funnel), on an outside
 * click and when focus leaves it. Fixed position under its funnel, so the table's scroll box does not clip it.
 */
@Component({
  selector: 'app-header-filter',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    role: 'dialog',
    '[attr.aria-label]': '"Filter " + label()',
    '[style.top.px]': 'position().top',
    '[style.left.px]': 'position().left',
    '(keydown.escape)': 'escape($event)',
    '(focusout)': 'focusLeft($event)',
    '(document:mousedown)': 'pointerDown($event)',
    '(window:scroll)': 'place()',
    '(window:resize)': 'place()',
  },
  styles: `
    :host { position: fixed; z-index: 40; width: 250px; background: #fff; border: 1px solid var(--ro-line-strong); border-radius: 6px; box-shadow: 0 8px 24px rgba(16, 24, 40, 0.14); padding: 12px; font-weight: 400; text-transform: none; letter-spacing: normal; color: var(--text); white-space: normal; }
    .title { font-size: 12px; font-weight: 600; color: var(--ro-muted); margin-bottom: 8px; }
    input[type='text'] { width: 100%; height: 36px; border: 1px solid var(--ro-line-strong); border-radius: 4px; padding: 0 10px; font: inherit; margin-bottom: 8px; }
    input[type='text']:focus { outline: 2px solid var(--ro-primary-soft); border-color: var(--ro-primary); }
    ul { list-style: none; margin: 0; padding: 0; max-height: 220px; overflow-y: auto; display: grid; gap: 2px; }
    label { display: flex; align-items: center; gap: 8px; padding: 4px 2px; cursor: pointer; font-size: 13px; }
    label input { width: 15px; height: 15px; accent-color: var(--ro-primary); }
    .none { color: var(--ro-muted); font-size: 13px; padding: 4px 2px; }
    .foot { display: flex; justify-content: space-between; border-top: 1px solid var(--ro-line); margin-top: 8px; padding-top: 8px; }
    .foot button { background: none; border: none; padding: 0; font: inherit; font-size: 13px; color: var(--ro-primary); cursor: pointer; }
    .foot button:hover { text-decoration: underline; }
    .foot button:focus-visible { outline: 2px solid var(--ro-primary); outline-offset: 2px; }
  `,
  template: `
    @if (kind() === 'text') {
      <div class="title" [id]="titleId">{{ label() }} contains</div>
      <input #box type="text" [attr.aria-labelledby]="titleId" placeholder="Type to filter" [value]="text()" (input)="typed(box.value)">
      <div class="foot"><button type="button" (click)="clear()">Clear</button></div>
    } @else {
      <div class="title" [id]="titleId">{{ label() }}</div>
      @if (values().length > searchFrom) {
        <input #searchBox type="text" aria-label="Search values" placeholder="Search values" [value]="search()" (input)="search.set(searchBox.value)">
      }
      <ul [attr.aria-labelledby]="titleId">
        @for (v of shown(); track v) {
          <li><label><input type="checkbox" [checked]="chosen().has(v)" (change)="toggle(v)"> {{ v || '(blank)' }}</label></li>
        } @empty { <li class="none">No values match.</li> }
      </ul>
      <div class="foot">
        <button type="button" (click)="selectShown()">Select all</button>
        <button type="button" (click)="clear()">Clear</button>
      </div>
    }
  `,
})
export class HeaderFilter {
  readonly label = input.required<string>();
  readonly kind = input.required<FilterKind>();
  /** The column's distinct values, for a value list. */
  readonly values = input<readonly string[]>([]);
  readonly filter = input<ColumnFilter | undefined>(undefined);
  /** The funnel button the popover belongs to. */
  readonly anchor = input.required<HTMLElement>();
  /** The new filter, or null when it is cleared. */
  readonly changed = output<ColumnFilter | null>();
  /** returnFocus: true when the funnel takes the focus back (Escape, or a click on nothing focusable). */
  readonly closed = output<{ returnFocus: boolean }>();

  private static nextId = 1;
  protected readonly titleId = `header-filter-${HeaderFilter.nextId++}`;
  protected readonly searchFrom = SEARCH_FROM;
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  protected readonly position = signal({ top: 0, left: 0 });
  protected readonly search = signal('');

  protected readonly text = computed(() => {
    const f = this.filter();
    return f?.kind === 'text' ? f.text : '';
  });
  protected readonly chosen = computed<ReadonlySet<string>>(() => {
    const f = this.filter();
    return f?.kind === 'values' ? f.values : new Set<string>();
  });
  protected readonly shown = computed(() => {
    const q = this.search().trim().toLowerCase();
    return q ? this.values().filter((v) => v.toLowerCase().includes(q)) : this.values();
  });

  constructor() {
    afterNextRender(() => {
      this.place();
      this.host.nativeElement.querySelector<HTMLInputElement>('input')?.focus();
    });
  }

  protected place() {
    const r = this.anchor().getBoundingClientRect();
    const left = Math.min(r.left - 8, document.documentElement.clientWidth - WIDTH - EDGE);
    this.position.set({ top: r.bottom + 6, left: Math.max(EDGE, left) });
  }

  protected typed(text: string) {
    this.changed.emit(text.trim() ? { kind: 'text', text } : null);
  }

  protected toggle(value: string) {
    const next = new Set(this.chosen());
    if (next.has(value)) next.delete(value);
    else next.add(value);
    this.changed.emit(next.size ? { kind: 'values', values: next } : null);
  }

  protected selectShown() {
    const next = new Set([...this.chosen(), ...this.shown()]);
    this.changed.emit(next.size ? { kind: 'values', values: next } : null);
  }

  protected clear() {
    this.search.set('');
    this.host.nativeElement.querySelectorAll<HTMLInputElement>('input[type="text"]').forEach((i) => (i.value = ''));
    this.changed.emit(null);
  }

  protected escape(event: Event) {
    event.stopPropagation();
    this.closed.emit({ returnFocus: true });
  }

  protected pointerDown(event: MouseEvent) {
    const target = event.target as Node | null;
    if (!target || this.host.nativeElement.contains(target) || this.anchor().contains(target)) return;
    const focusable = target instanceof Element && target.closest('a, button, input, select, textarea, [tabindex]');
    this.closed.emit({ returnFocus: !focusable });
  }

  protected focusLeft(event: FocusEvent) {
    const next = event.relatedTarget as Node | null;
    if (next && !this.host.nativeElement.contains(next) && !this.anchor().contains(next)) this.closed.emit({ returnFocus: false });
  }
}
