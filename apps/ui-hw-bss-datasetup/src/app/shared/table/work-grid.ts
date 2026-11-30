import { NgTemplateOutlet } from '@angular/common';
import { ChangeDetectionStrategy, Component, TemplateRef, computed, contentChild, contentChildren, input, model, output, signal } from '@angular/core';
import { HeaderFilter } from './header-filter';
import { ColumnFilter, Filters, Sort, cellText, distinctValues, isActive } from './table.model';
import { OuterChip, WorkCell, WorkColumn, WorkRow, WorkRowDetail } from './work-grid.model';

export interface RowOpened { id: string; trigger: HTMLElement; }

const fmt = (n: number) => n.toLocaleString('en-US');

/**
 * The work table of the setup screens. The owner holds its state (filters, sort, page, selection, expanded rows)
 * and passes the filtered, sorted rows in, so counts and bulk actions elsewhere on the page use the same rows.
 * - Header sort and filter funnels (the read-only grid's popover), filter chips with "Clear filters".
 * - Optional selection by row id, kept across pages, sorting and filtering; Shift-click selects a range;
 *   the header box selects the page, then offers every matching row.
 * - Optional row action (opens a drawer), expandable rows, cell templates and paging "1 – 50 (of N)".
 */
@Component({
  selector: 'app-work-grid',
  imports: [HeaderFilter, NgTemplateOutlet],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host { display: block; }
    .tools { display: flex; flex-wrap: wrap; gap: 6px 10px; align-items: center; margin-bottom: 8px; min-height: 4px; }
    .fchip { display: inline-flex; align-items: center; gap: 4px; background: var(--ro-primary-soft); color: var(--ro-primary-ink); border-radius: 14px; padding: 2px 4px 2px 10px; font-size: 12.5px; max-width: 100%; }
    .fchip span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; max-width: 420px; }
    .fchip button { border: none; background: none; cursor: pointer; color: inherit; width: 20px; height: 20px; border-radius: 50%; font-size: 14px; line-height: 1; }
    .fchip button:hover { background: #d4e1f6; }
    .link { background: none; border: none; padding: 0; font: inherit; font-size: 12.5px; color: var(--ro-primary); cursor: pointer; }
    .link:hover { text-decoration: underline; }
    .selline { font-size: 12.5px; color: var(--ro-muted); margin: 0 0 8px; }
    .wrap { position: relative; overflow-x: auto; border-top: 1px solid var(--ro-line-strong); }
    table { width: 100%; border-collapse: collapse; font-size: 13.5px; }
    th { text-align: left; font-weight: 600; font-size: 13px; padding: 10px; border-bottom: 1px solid var(--ro-line-strong); white-space: nowrap; }
    td { padding: 0 10px; height: 44px; border-bottom: 1px solid var(--ro-line); vertical-align: middle; white-space: nowrap; }
    tbody tr:hover td { background: var(--ro-row-hover); }
    tr.sel td { background: #f5f8fe; }
    tr.detail td { background: #fbfcfe; height: auto; padding: 10px 10px 12px 44px; white-space: normal; }
    td.wrap-text { white-space: normal; padding-top: 8px; padding-bottom: 8px; }
    th.narrow, td.narrow { width: 36px; padding-right: 0; }
    .th { display: inline-flex; align-items: center; gap: 4px; }
    .sort { background: none; border: none; padding: 2px 0; font: inherit; font-weight: 600; color: var(--text); cursor: pointer; display: inline-flex; align-items: center; gap: 4px; }
    .arrow { color: var(--ro-faint); font-weight: 400; }
    .sorted .arrow { color: var(--ro-primary); }
    .funnel { background: none; border: none; padding: 3px; border-radius: 4px; color: var(--ro-faint); cursor: pointer; display: inline-grid; place-items: center; }
    .funnel:hover, .funnel[aria-expanded='true'] { background: var(--ro-primary-soft); color: var(--ro-primary); }
    .funnel.on { color: var(--ro-primary); }
    button:focus-visible, input:focus-visible { outline: 2px solid var(--ro-primary); outline-offset: 2px; }
    .box { width: 16px; height: 16px; cursor: pointer; accent-color: var(--ro-primary); vertical-align: middle; }
    .code { font-family: Consolas, ui-monospace, monospace; font-size: 12.5px; }
    .long { display: inline-block; max-width: 260px; overflow: hidden; text-overflow: ellipsis; vertical-align: middle; }
    .tag { display: inline-block; border: 1px solid var(--ro-line-strong); border-radius: 4px; padding: 0 6px; margin: 0 4px 0 0; font-size: 12px; color: var(--ro-muted); }
    .blank { color: var(--ro-faint); }
    .icon { border: 1px solid transparent; background: none; width: 28px; height: 28px; border-radius: 4px; cursor: pointer; color: var(--ro-muted); font-size: 18px; line-height: 1; }
    .icon:hover { border-color: var(--ro-line-strong); color: var(--ro-primary); }
    .empty { text-align: center; padding: 36px 0; color: var(--ro-muted); white-space: normal; }
    .pager { display: flex; justify-content: flex-end; align-items: center; gap: 10px; color: var(--ro-muted); padding-top: 12px; font-size: 13px; }
    .pager button { width: 30px; height: 30px; border: 1px solid var(--ro-line); background: #fff; border-radius: 4px; cursor: pointer; color: var(--text); font-size: 16px; line-height: 1; }
    .pager button:disabled { color: var(--ro-faint); cursor: default; background: #f7f8fa; }
  `,
  template: `
    @if (chipList().length || outerFiltered()) {
      <div class="tools">
        @for (c of chipList(); track c.key) {
          <span class="fchip"><span [title]="c.label">{{ c.label }}</span><button type="button" [attr.aria-label]="'Remove filter ' + c.label" (click)="removeChip(c)">×</button></span>
        }
        <button type="button" class="link" (click)="clearAll()">Clear filters</button>
      </div>
    }
    @if (selectable()) {
      @if (allMatchingSelected() && total() > pageRows().length) {
        <p class="selline" aria-live="polite">All {{ fmt(total()) }} {{ nouns() }} that match the filters are selected.</p>
      } @else if (pageSelected() === pageRows().length && pageRows().length && total() > pageRows().length) {
        <p class="selline" aria-live="polite">All {{ pageRows().length }} {{ nouns() }} on this page are selected.
          <button type="button" class="link" (click)="selectMatching()">Select all {{ fmt(total()) }} {{ nouns() }} that match the filters</button></p>
      }
    }
    <div class="wrap">
      <table>
        <caption class="sr-only">{{ caption() }}, {{ fmt(total()) }} {{ total() === 1 ? noun() : nouns() }}</caption>
        <thead>
          <tr>
            @if (detail()) { <th class="narrow"><span class="sr-only">Expand</span></th> }
            @if (selectable()) {
              <th class="narrow"><input type="checkbox" class="box" [attr.aria-label]="'Select the ' + nouns() + ' on this page'"
                     [checked]="pageRows().length > 0 && pageSelected() === pageRows().length"
                     [indeterminate]="pageSelected() > 0 && pageSelected() < pageRows().length" (change)="togglePage()"></th>
            }
            @for (c of columns(); track c.key) {
              <th scope="col" [attr.aria-sort]="c.sortable === false ? null : ariaSort(c.key)">
                @if (c.hiddenLabel) { <span class="sr-only">{{ c.label }}</span> }
                @else {
                  <span class="th">
                    @if (c.sortable === false) { {{ c.label }} }
                    @else {
                      <button type="button" class="sort" [class.sorted]="sort()?.key === c.key" (click)="toggleSort(c.key)">
                        {{ c.label }}<span class="arrow" aria-hidden="true">{{ arrow(c.key) }}</span>
                      </button>
                    }
                    @if (c.filter) {
                      <button #funnel type="button" class="funnel" [class.on]="active(c.key)" aria-haspopup="dialog"
                              [attr.aria-expanded]="openKey() === c.key" [attr.aria-label]="'Filter ' + c.label + (active(c.key) ? ' (filtered)' : '')"
                              [title]="'Filter ' + c.label" (click)="openKey.set(openKey() === c.key ? null : c.key)">
                        <svg width="13" height="13" viewBox="0 0 24 24" [attr.fill]="active(c.key) ? 'currentColor' : 'none'" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M3 4h18l-7 8.5V19l-4 2v-8.5z"/></svg>
                      </button>
                      @if (openKey() === c.key) {
                        <app-header-filter [label]="c.label" [kind]="c.filter" [values]="valuesOf(c.key)" [filter]="filters()[c.key]" [anchor]="funnel"
                                           (changed)="setFilter(c.key, $event)" (closed)="closeFilter(funnel, $event.returnFocus)" />
                      }
                    }
                  </span>
                }
              </th>
            }
            @if (openable()) { <th class="narrow"><span class="sr-only">Open</span></th> }
          </tr>
        </thead>
        <tbody>
          @for (r of pageRows(); track r.id) {
            <tr [class.sel]="selected().has(r.id)">
              @if (detail()) {
                <td class="narrow"><button type="button" class="icon" [attr.aria-expanded]="expanded().has(r.id)"
                        [attr.aria-label]="(expanded().has(r.id) ? 'Hide details of ' : 'Show details of ') + r.id" (click)="toggleExpanded(r.id)">{{ expanded().has(r.id) ? '▾' : '▸' }}</button></td>
              }
              @if (selectable()) {
                <td class="narrow"><input type="checkbox" class="box" [attr.aria-label]="'Select ' + r.id" [checked]="selected().has(r.id)" (click)="pick(r.id, $event)"></td>
              }
              @for (c of columns(); track c.key) {
                <td [class.code]="c.cell === 'code'" [class.wrap-text]="c.wrap">
                  @switch (c.cell) {
                    @case ('template') {
                      @if (templates().get(c.key); as t) { <ng-container [ngTemplateOutlet]="t" [ngTemplateOutletContext]="{ $implicit: r.id }" /> }
                    }
                    @case ('tags') {
                      @for (t of tagsOf(r, c.key); track t) { <span class="tag">{{ t }}</span> } @empty { <span class="blank">—</span> }
                    }
                    @case ('chip') { <span [class]="'chip ' + (r.tones?.[c.key] ?? '')">{{ r.cells[c.key] }}</span> }
                    @case ('long') {
                      @if (text(r, c.key); as v) { <span class="long" [title]="v">{{ v }}</span> } @else { <span class="blank">—</span> }
                    }
                    @default {
                      @if (text(r, c.key); as v) { {{ v }} } @else { <span class="blank">—</span> }
                    }
                  }
                </td>
              }
              @if (openable()) {
                <td class="narrow"><button type="button" class="icon" [attr.aria-label]="openLabel() + ' ' + r.id" (click)="open(r.id, $event)">›</button></td>
              }
            </tr>
            @if (expanded().has(r.id) && detail(); as d) {
              <tr class="detail"><td [attr.colspan]="span()"><ng-container [ngTemplateOutlet]="d.template" [ngTemplateOutletContext]="{ $implicit: r.id }" /></td></tr>
            }
          } @empty {
            <tr><td [attr.colspan]="span()"><div class="empty">{{ source().length || outerFiltered() ? 'No ' + nouns() + ' match the filters.' : emptyText() }}</div></td></tr>
          }
        </tbody>
      </table>
    </div>
    @if (total() > pageRows().length || safePage() > 0) {
      <div class="pager">
        <span aria-live="polite">{{ fmt(first()) }} – {{ fmt(last()) }} (of {{ fmt(total()) }})</span>
        <button type="button" aria-label="Previous page" [disabled]="safePage() === 0" (click)="page.set(safePage() - 1)">‹</button>
        <button type="button" aria-label="Next page" [disabled]="safePage() >= pages() - 1" (click)="page.set(safePage() + 1)">›</button>
      </div>
    } @else if (total()) {
      <div class="pager"><span>{{ fmt(total()) }} {{ total() === 1 ? noun() : nouns() }}</span></div>
    }
  `,
})
export class WorkGrid {
  readonly columns = input.required<readonly WorkColumn[]>();
  /** Every row of the current view, before the header filters; the value lists of the filters come from them. */
  readonly source = input.required<readonly WorkRow[]>();
  /** The rows to show: `source` filtered and sorted by the owner. */
  readonly rows = input.required<readonly WorkRow[]>();
  readonly caption = input.required<string>();
  readonly noun = input('row');
  readonly emptyText = input('No rows.');
  readonly pageSize = input(50);
  readonly selectable = input(false);
  readonly openable = input(false);
  readonly openLabel = input('Open');
  /** Filters set outside the headers, shown as chips before the column filters. */
  readonly chips = input<readonly OuterChip[]>([]);
  /** A filter outside the grid (search, rule) narrowed `source`; an empty table then says no rows match. */
  readonly outerFiltered = input(false);

  readonly filters = model<Filters>({});
  readonly sort = model<Sort | null>(null);
  readonly page = model(0);
  readonly selected = model<ReadonlySet<string>>(new Set());
  readonly expanded = model<ReadonlySet<string>>(new Set());

  readonly opened = output<RowOpened>();
  readonly chipRemoved = output<string>();
  /** "Clear filters" was used; the owner clears its outer filters too. */
  readonly clearedAll = output<void>();

  private readonly cellTemplates = contentChildren(WorkCell);
  protected readonly detail = contentChild(WorkRowDetail);
  protected readonly fmt = fmt;
  protected readonly openKey = signal<string | null>(null);
  private anchor: string | null = null;

  protected readonly nouns = computed(() => `${this.noun()}s`);
  protected readonly templates = computed(() => new Map<string, TemplateRef<{ $implicit: string }>>(this.cellTemplates().map((t) => [t.key(), t.template])));
  protected readonly span = computed(() => this.columns().length + (this.selectable() ? 1 : 0) + (this.openable() ? 1 : 0) + (this.detail() ? 1 : 0));
  protected readonly total = computed(() => this.rows().length);
  protected readonly pages = computed(() => Math.max(1, Math.ceil(this.total() / this.pageSize())));
  protected readonly safePage = computed(() => Math.min(this.page(), this.pages() - 1));
  protected readonly pageRows = computed(() => this.rows().slice(this.safePage() * this.pageSize(), (this.safePage() + 1) * this.pageSize()));
  protected readonly first = computed(() => (this.total() ? this.safePage() * this.pageSize() + 1 : 0));
  protected readonly last = computed(() => Math.min(this.total(), (this.safePage() + 1) * this.pageSize()));
  protected readonly pageSelected = computed(() => this.pageRows().filter((r) => this.selected().has(r.id)).length);
  protected readonly allMatchingSelected = computed(() => this.total() > 0 && this.rows().every((r) => this.selected().has(r.id)));
  private readonly distinct = computed(() => {
    const rows = this.source();
    return new Map(this.columns().filter((c) => c.filter === 'values').map((c) => [c.key, distinctValues(rows, c.key)]));
  });
  protected readonly chipList = computed<OuterChip[]>(() => {
    const labels = new Map(this.columns().map((c) => [c.key, c.label]));
    const columnChips = Object.entries(this.filters()).filter(([, f]) => isActive(f)).map(([key, f]) => ({
      key: `column:${key}`,
      label: `${labels.get(key) ?? key}: ${f.kind === 'text' ? f.text : [...f.values].join(', ')}`,
    }));
    return [...this.chips(), ...columnChips];
  });

  protected active(key: string) { return isActive(this.filters()[key]); }
  protected valuesOf(key: string) { return this.distinct().get(key) ?? []; }
  protected text(row: WorkRow, key: string) { return cellText(row.cells[key]); }
  protected tagsOf(row: WorkRow, key: string): readonly string[] {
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

  protected removeChip(chip: OuterChip) {
    if (chip.key.startsWith('column:')) this.setFilter(chip.key.slice(7), null);
    else this.chipRemoved.emit(chip.key);
  }

  protected clearAll() {
    this.filters.set({});
    this.page.set(0);
    this.openKey.set(null);
    this.clearedAll.emit();
  }

  /** A click on a row box; with Shift, every row between the last clicked one and this one is selected. */
  protected pick(id: string, event: MouseEvent) {
    const next = new Set(this.selected());
    const ids = this.rows().map((r) => r.id);
    const from = this.anchor ? ids.indexOf(this.anchor) : -1;
    if (event.shiftKey && from >= 0) {
      const to = ids.indexOf(id);
      ids.slice(Math.min(from, to), Math.max(from, to) + 1).forEach((x) => next.add(x));
    } else if (next.has(id)) next.delete(id);
    else next.add(id);
    this.anchor = id;
    this.selected.set(next);
  }

  protected togglePage() {
    const next = new Set(this.selected());
    const all = this.pageSelected() === this.pageRows().length;
    this.pageRows().forEach((r) => (all ? next.delete(r.id) : next.add(r.id)));
    this.selected.set(next);
  }

  protected selectMatching() {
    this.selected.set(new Set([...this.selected(), ...this.rows().map((r) => r.id)]));
  }

  protected toggleExpanded(id: string) {
    const next = new Set(this.expanded());
    if (next.has(id)) next.delete(id);
    else next.add(id);
    this.expanded.set(next);
  }

  protected open(id: string, event: MouseEvent) {
    this.opened.emit({ id, trigger: event.currentTarget as HTMLElement });
  }
}
