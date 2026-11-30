import { ChangeDetectionStrategy, Component, computed, effect, input, output, signal, untracked } from '@angular/core';
import { HeaderFilter } from './header-filter';
import {
  ColumnFilter, Filters, GridColumn, GridRow, Sort, anyActive, applyFilters, distinctValues, isActive, sortRows,
} from './table.model';

const PAGE_SIZE = 10;

/**
 * Read-only table with a sort arrow on every header, a filter funnel on filterable headers,
 * a "Clear filters" link and paging "1 – 10 (of N)". Filters, sort and page reset when `stateKey` changes.
 */
@Component({
  selector: 'app-data-grid',
  imports: [HeaderFilter],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host { display: block; }
    .tools { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 10px; min-height: 22px; }
    .hint { font-size: 12.5px; color: var(--ro-muted); }
    .link { background: none; border: none; padding: 0; font: inherit; font-size: 13px; color: var(--ro-primary); cursor: pointer; }
    .link:hover { text-decoration: underline; }
    .wrap { overflow-x: auto; border-top: 1px solid var(--ro-line-strong); }
    table { width: 100%; border-collapse: collapse; font-size: 13.5px; }
    th { text-align: left; font-weight: 600; font-size: 13px; padding: 10px 12px; border-bottom: 1px solid var(--ro-line-strong); white-space: nowrap; }
    td { padding: 11px 12px; border-bottom: 1px solid var(--ro-line); vertical-align: top; }
    tbody tr:hover td { background: var(--ro-row-hover); }
    .th { display: inline-flex; align-items: center; gap: 4px; }
    .sort { background: none; border: none; padding: 2px 0; font: inherit; font-weight: 600; color: var(--text); cursor: pointer; display: inline-flex; align-items: center; gap: 4px; }
    .arrow { color: var(--ro-faint); font-weight: 400; }
    .sorted .arrow { color: var(--ro-primary); }
    .funnel { background: none; border: none; padding: 3px; border-radius: 4px; color: var(--ro-faint); cursor: pointer; display: inline-grid; place-items: center; }
    .funnel:hover, .funnel[aria-expanded='true'] { background: var(--ro-primary-soft); color: var(--ro-primary); }
    .funnel.on { color: var(--ro-primary); }
    button:focus-visible { outline: 2px solid var(--ro-primary); outline-offset: 2px; }
    .code { font-family: Consolas, ui-monospace, monospace; font-size: 12.5px; }
    .tag { display: inline-block; border: 1px solid var(--ro-line-strong); border-radius: 4px; padding: 0 6px; margin: 0 4px 2px 0; font-size: 12px; color: var(--ro-muted); }
    .blank { color: var(--ro-faint); }
    .empty { text-align: center; padding: 40px 0; color: var(--ro-muted); }
    .empty svg { display: block; margin: 0 auto 12px; }
    .pager { display: flex; justify-content: flex-end; align-items: center; gap: 10px; color: var(--ro-muted); padding-top: 14px; font-size: 13px; }
    .pager button { width: 30px; height: 30px; border: 1px solid var(--ro-line); background: #fff; border-radius: 4px; cursor: pointer; color: var(--text); font-size: 16px; line-height: 1; }
    .pager button:disabled { color: var(--ro-faint); cursor: default; background: #f7f8fa; }
  `,
  template: `
    <div class="tools">
      <span class="hint">Use the filter icon in a column header to filter it.</span>
      @if (filtering()) { <button type="button" class="link" (click)="clearAll()">Clear filters</button> }
    </div>
    <div class="wrap">
      <table>
        <caption class="sr-only">{{ caption() }}, {{ total() }} row{{ total() === 1 ? '' : 's' }}</caption>
        <thead>
          <tr>
            @for (c of columns(); track c.key) {
              <th scope="col" [attr.aria-sort]="ariaSort(c.key)">
                <span class="th">
                  <button type="button" class="sort" [class.sorted]="sort()?.key === c.key" (click)="toggleSort(c.key)">
                    {{ c.label }}<span class="arrow" aria-hidden="true">{{ arrow(c.key) }}</span>
                  </button>
                  @if (c.filter) {
                    <button #funnel type="button" class="funnel" [class.on]="active(c.key)" aria-haspopup="dialog"
                            [attr.aria-expanded]="openKey() === c.key" [attr.aria-label]="'Filter ' + c.label + (active(c.key) ? ' (filtered)' : '')"
                            [title]="'Filter ' + c.label" (click)="toggleFilter(c.key)">
                      <svg width="13" height="13" viewBox="0 0 24 24" [attr.fill]="active(c.key) ? 'currentColor' : 'none'" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M3 4h18l-7 8.5V19l-4 2v-8.5z"/></svg>
                    </button>
                    @if (openKey() === c.key) {
                      <app-header-filter [label]="c.label" [kind]="c.filter" [values]="valuesOf(c.key)" [filter]="filters()[c.key]" [anchor]="funnel"
                                         (changed)="setFilter(c.key, $event)" (closed)="closeFilter(funnel, $event.returnFocus)" />
                    }
                  }
                </span>
              </th>
            }
          </tr>
        </thead>
        <tbody>
          @for (r of pageRows(); track r.id) {
            <tr>
              @for (c of columns(); track c.key) {
                <td [class.code]="c.cell === 'code'">
                  @if (c.cell === 'tags') {
                    @for (t of tagsOf(r, c.key); track t) { <span class="tag">{{ t }}</span> } @empty { <span class="blank">—</span> }
                  } @else { {{ r.cells[c.key] || '—' }} }
                </td>
              }
            </tr>
          } @empty {
            <tr><td [attr.colspan]="columns().length">
              <div class="empty">
                <svg width="120" height="80" viewBox="0 0 120 80" fill="none" stroke="#c5cdd8" stroke-width="2" aria-hidden="true"><rect x="38" y="8" width="44" height="54" rx="3"/><path d="M60 62v12M48 74h24M46 22h28M46 32h28M46 42h18"/></svg>
                {{ rows().length ? 'No records match your filters.' : emptyText() }}
              </div>
            </td></tr>
          }
        </tbody>
      </table>
    </div>
    @if (total()) {
      <div class="pager">
        <span aria-live="polite">{{ first() }} – {{ last() }} (of {{ total() }})</span>
        <button type="button" aria-label="Previous page" [disabled]="safePage() === 0" (click)="page.set(safePage() - 1)">‹</button>
        <button type="button" aria-label="Next page" [disabled]="safePage() >= pages() - 1" (click)="page.set(safePage() + 1)">›</button>
      </div>
    }
  `,
})
export class DataGrid {
  readonly columns = input.required<readonly GridColumn[]>();
  readonly rows = input.required<readonly GridRow[]>();
  /** Accessible name of the table. */
  readonly caption = input.required<string>();
  readonly emptyText = input('No records.');
  /** Filters, sort and page start over when this changes (another tab or scope). */
  readonly stateKey = input('');
  /** A filter outside the grid is active (for example the page's plan picker); "Clear filters" then shows too. */
  readonly outsideFilter = input(false);
  /** "Clear filters" was used; the page clears its own filters. */
  readonly clearedAll = output<void>();

  protected readonly filters = signal<Filters>({});
  protected readonly sort = signal<Sort | null>(null);
  protected readonly page = signal(0);
  protected readonly openKey = signal<string | null>(null);

  protected readonly filtering = computed(() => anyActive(this.filters()) || this.outsideFilter());
  private readonly visible = computed(() => sortRows(applyFilters(this.rows(), this.filters()), this.sort()));
  protected readonly total = computed(() => this.visible().length);
  protected readonly pages = computed(() => Math.max(1, Math.ceil(this.total() / PAGE_SIZE)));
  /** The page, kept inside the range when filters shrink the rows. */
  protected readonly safePage = computed(() => Math.min(this.page(), this.pages() - 1));
  protected readonly pageRows = computed(() => this.visible().slice(this.safePage() * PAGE_SIZE, (this.safePage() + 1) * PAGE_SIZE));
  protected readonly first = computed(() => this.safePage() * PAGE_SIZE + 1);
  protected readonly last = computed(() => Math.min(this.total(), (this.safePage() + 1) * PAGE_SIZE));
  private readonly distinct = computed(() => {
    const rows = this.rows();
    return new Map(this.columns().filter((c) => c.filter === 'values').map((c) => [c.key, distinctValues(rows, c.key)]));
  });

  constructor() {
    effect(() => {
      this.stateKey();
      untracked(() => this.reset());
    });
  }

  protected active(key: string) { return isActive(this.filters()[key]); }
  protected valuesOf(key: string) { return this.distinct().get(key) ?? []; }
  protected tagsOf(row: GridRow, key: string): readonly string[] {
    const v = row.cells[key];
    return Array.isArray(v) ? v : v ? [v as string] : [];
  }

  protected arrow(key: string) {
    const s = this.sort();
    return s?.key === key ? (s.direction > 0 ? '↑' : '↓') : '↕';
  }

  protected ariaSort(key: string) {
    const s = this.sort();
    return s?.key === key ? (s.direction > 0 ? 'ascending' : 'descending') : 'none';
  }

  protected toggleSort(key: string) {
    const s = this.sort();
    this.sort.set(s?.key === key ? { key, direction: s.direction > 0 ? -1 : 1 } : { key, direction: 1 });
    this.page.set(0);
  }

  protected toggleFilter(key: string) {
    this.openKey.set(this.openKey() === key ? null : key);
  }

  protected setFilter(key: string, filter: ColumnFilter | null) {
    const next = { ...this.filters() };
    if (filter) next[key] = filter;
    else delete next[key];
    this.filters.set(next);
    this.page.set(0);
  }

  protected closeFilter(funnel: HTMLElement, returnFocus: boolean) {
    this.openKey.set(null);
    if (returnFocus) setTimeout(() => funnel.focus());
  }

  protected clearAll() {
    this.reset();
    this.clearedAll.emit();
  }

  private reset() {
    this.filters.set({});
    this.sort.set(null);
    this.page.set(0);
    this.openKey.set(null);
  }
}
