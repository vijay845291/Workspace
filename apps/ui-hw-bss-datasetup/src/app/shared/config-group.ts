import { ChangeDetectionStrategy, Component, computed, input, output, signal } from '@angular/core';
import { ConfigColumn, ConfigGroupView, ConfigPart, ConfigRow } from '../core/config-groups';
import { ConfigGroupDef, ROW_STATUS, columnLabel } from '../core/labels';
import { RowStatus } from '../core/models';
import { DayPipe } from './pipes';

/** A row action: the parent row's part (null for the parent row itself), the parent id and the row (null when adding). */
export interface PartAction { part: ConfigPart | null; parentId: number | null; row: ConfigRow | null; }
export interface PartUpload { part: ConfigPart; parentId: number; file: File; }
type Filter = 'ALL' | RowStatus;

const FILTERS: { key: Filter; label: string }[] = [
  { key: 'ALL', label: 'All' }, { key: 'ACTIVE', label: 'Active' }, { key: 'FUTURE', label: 'Future' }, { key: 'EXPIRED', label: 'Expired' },
];

/**
 * One configuration group (D-31). The parent rows are listed on the left. Choosing one opens its parts as a side list
 * (for example Flags and Configs of a rule set; Plans, Quarters, NAICS defaults, Disability options and Default plans of a
 * bundle); the chosen part's table is shown on the right. Every row of every date is listed with its status; filters and
 * search narrow the table. Actions follow the change rule (BR-03): rows that started before the new plan year are ended,
 * rows that start with it are deleted, rows that ended before it are read only.
 */
@Component({
  selector: 'app-config-group',
  imports: [DayPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    .cg { display: grid; grid-template-columns: minmax(240px, 300px) 1fr; border-top: 1px solid var(--border-soft); min-height: 360px; }
    .cg-list { border-right: 1px solid var(--border-soft); margin: 0; padding: 0; list-style: none; }
    .cg-list button { all: unset; box-sizing: border-box; display: block; width: 100%; padding: 11px 16px; cursor: pointer; border-bottom: 1px solid var(--border-soft); }
    .cg-list button:hover { background: var(--surface-2, #f7f9fc); }
    .cg-list button.on { background: var(--accent-tint); box-shadow: inset 3px 0 0 var(--accent); }
    .cg-list button:focus-visible { outline: 2px solid var(--accent); outline-offset: -2px; }
    .cg-list b { display: block; font-size: 13.5px; }
    .cg-tabs { display: flex; gap: 4px; flex-wrap: wrap; padding: 12px 20px 0; border-bottom: 1px solid var(--border-soft); }
    .cg-tabs button { all: unset; box-sizing: border-box; display: inline-flex; align-items: center; gap: 6px; padding: 8px 12px; margin-bottom: -1px; font-size: 13.5px; color: var(--text-2, #334155); cursor: pointer; border-bottom: 2px solid transparent; }
    .cg-tabs button:hover { color: var(--accent-ink, #0f5e58); }
    .cg-tabs button.on { color: var(--accent-ink, #0f5e58); font-weight: 600; border-bottom-color: var(--accent); }
    .cg-tabs button:focus-visible { outline: 2px solid var(--accent); outline-offset: -2px; }
    .cg-tabs .count { font-size: 12px; padding: 1px 7px; border-radius: 999px; background: var(--grey-bg); color: var(--muted); }
    .cg-detail { min-width: 0; padding-bottom: 12px; }
    .facts { display: flex; flex-wrap: wrap; gap: 8px 28px; padding: 4px 20px 8px; }
    .facts div { font-size: 13px; }
    .facts span { display: block; color: var(--muted); font-size: 11.5px; }
    .part-head { display: flex; align-items: center; gap: 10px; padding: 14px 20px 6px; }
    .part-head h4 { margin: 0; font-size: 14px; }
    .st { display: inline-flex; align-items: center; gap: 6px; font-size: 12.5px; white-space: nowrap; }
    .st.green .dot { background: var(--green); } .st.blue .dot { background: var(--blue); } .st.grey .dot { background: var(--grey); }
    .st.grey { color: var(--muted); }
    tr.expired td { color: var(--muted); }
    td.nowrap { white-space: nowrap; }
    @media (max-width: 860px) { .cg { grid-template-columns: 1fr; } .cg-list { border-right: 0; } }
  `,
  template: `
    <div class="cg">
      <div>
        <ul class="cg-list" [attr.aria-label]="def().title">
          @for (i of view().items; track i.id) {
            <li>
              <button type="button" [class.on]="i.id === item()?.id" [attr.aria-current]="i.id === item()?.id ? 'true' : null" (click)="pickItem(i.id)">
                <b>{{ titleOf(i) }}</b>
              </button>
            </li>
          } @empty { <li class="empty">No {{ def().title.toLowerCase() }} yet.</li> }
        </ul>
        @if (canWriteRoot()) {
          <div style="padding: 12px 16px"><button type="button" class="btn sm" (click)="add.emit({ part: null, parentId: null, row: null })">Add {{ def().itemName.toLowerCase() }}</button></div>
        }
      </div>

      <div class="cg-detail">
        @if (item(); as i) {
          <div class="part-head" style="padding-top: 16px">
            <h3 style="margin: 0; font-size: 16px">{{ titleOf(i) }}</h3>
            @if (i.status) { <span [class]="'st ' + tone(i.status)"><span class="dot"></span>{{ label(i.status) }}</span> }
            <span class="spacer"></span>
            @if (canWriteRoot()) {
              @if (canChange(view().root, i)) { <button type="button" class="btn sm" (click)="edit.emit({ part: null, parentId: null, row: i })">Change</button> }
              @if (canEnd(view().root, i)) { <button type="button" class="btn sm" (click)="end.emit({ part: null, parentId: null, row: i })">End</button> }
              @if (canDelete(view().root, i)) { <button type="button" class="btn sm danger" (click)="remove.emit({ part: null, parentId: null, row: i })">Delete</button> }
            }
          </div>
          <div class="facts">
            @for (c of view().root.columns; track c.json) { <div><span>{{ columnLabel(c.json) }}</span>{{ display()(c, i[c.json]) }}</div> }
            @if (view().root.dated) {
              <div><span>Effective</span>{{ i.effectiveDate | day }}</div><div><span>Ends</span>{{ i.endDate | day }}</div>
            }
          </div>

          @if (view().parts.length) {
            <nav class="cg-tabs" [attr.aria-label]="titleOf(i) + ' sections'">
              @for (p of view().parts; track p.key) {
                <button type="button" [class.on]="p.key === activePart()?.key" [attr.aria-current]="p.key === activePart()?.key ? 'true' : null"
                        (click)="partKey.set(p.key)">
                  {{ partTitle(p) }}<span class="count">{{ rowsOf(i, p).length }}</span>
                </button>
              }
            </nav>
          }

          @if (activePart(); as p) {
            <section>
              <div class="row" style="padding: 10px 20px 0; gap: 6px; flex-wrap: wrap" role="group" aria-label="Show rows">
                <input class="input" type="search" style="width: 240px; height: 32px" placeholder="Search" aria-label="Search rows"
                       [value]="search()" (input)="onSearch($event)">
                @for (f of filters; track f.key) {
                  <button type="button" class="pill" [class.on]="filter() === f.key" [attr.aria-pressed]="filter() === f.key" (click)="filter.set(f.key)">
                    {{ f.label }}<span class="count">{{ counts()[f.key] }}</span>
                  </button>
                }
              </div>
              <div class="part-head">
                <h4>{{ partTitle(p) }}</h4><span class="small muted">{{ rowsOf(i, p).length }}</span>
                <span class="spacer"></span>
                @if (editable() && p.uploadTarget) {
                  <label class="btn sm">Upload CSV<input type="file" accept=".csv" class="sr-only" (change)="pick($event, p, i.id)"></label>
                }
                @if (editable()) { <button type="button" class="btn sm" (click)="add.emit({ part: p, parentId: i.id, row: null })">Add</button> }
              </div>
              <div class="table-wrap" style="max-height: 640px">
                <table class="data">
                  <thead>
                    <tr>
                      @for (c of columnsOf(p); track c.json) { <th>{{ columnLabel(c.json) }}</th> }
                      @if (p.dated) { <th>Effective</th><th>Ends</th> }
                      <th>Status</th>
                      @if (editable()) { <th><span class="sr-only">Actions</span></th> }
                    </tr>
                  </thead>
                  <tbody>
                    @for (r of shown(i, p); track r.id) {
                      <tr [class.expired]="r.status === 'EXPIRED'">
                        @for (c of columnsOf(p); track c.json) { <td [class.mono]="c.type === 'STRING' && c.json.endsWith('Code')">{{ display()(c, r[c.json]) }}</td> }
                        @if (p.dated) { <td class="nowrap">{{ r.effectiveDate | day }}</td><td class="nowrap">{{ r.endDate | day }}</td> }
                        <td>@if (r.status) { <span [class]="'st ' + tone(r.status)"><span class="dot"></span>{{ label(r.status) }}</span> }</td>
                        @if (editable()) {
                          <td style="text-align: right; white-space: nowrap">
                            @if (canChange(p, r)) { <button type="button" class="btn sm" (click)="edit.emit({ part: p, parentId: i.id, row: r })">Change</button> }
                            @if (canEnd(p, r)) { <button type="button" class="btn sm" (click)="end.emit({ part: p, parentId: i.id, row: r })">End</button> }
                            @if (canDelete(p, r)) { <button type="button" class="btn sm danger" (click)="remove.emit({ part: p, parentId: i.id, row: r })">Delete</button> }
                          </td>
                        }
                      </tr>
                    } @empty {
                      <tr><td [attr.colspan]="columnsOf(p).length + (p.dated ? 3 : 1) + (editable() ? 1 : 0)" class="empty">No rows.</td></tr>
                    }
                  </tbody>
                </table>
              </div>
            </section>
          }
        } @else {
          <div class="empty">Choose {{ def().itemName.toLowerCase() }} on the left.</div>
        }
      </div>
    </div>
  `,
})
export class ConfigGroup {
  readonly view = input.required<ConfigGroupView>();
  readonly def = input.required<ConfigGroupDef>();
  /** Formats a cell: foreign keys as names, flags as Yes/No, dates as days. */
  readonly display = input.required<(column: ConfigColumn, value: unknown) => string>();
  readonly editable = input(false);
  /** First day of the new plan year: rows ending before it are read only; rows starting on or after it are deleted, not ended. */
  readonly planYearStart = input('');
  readonly selectedId = input<number | null>(null);

  readonly select = output<number>();
  readonly add = output<PartAction>();
  readonly edit = output<PartAction>();
  readonly end = output<PartAction>();
  readonly remove = output<PartAction>();
  readonly upload = output<PartUpload>();

  protected readonly filters = FILTERS;
  protected readonly filter = signal<Filter>('ALL');
  protected readonly search = signal('');
  /** The part chosen in the side list of the selected row; null means the first part. */
  protected readonly partKey = signal<string | null>(null);
  protected readonly columnLabel = columnLabel;

  protected readonly item = computed<ConfigRow | null>(() => {
    const items = this.view().items;
    return items.find((i) => i.id === this.selectedId()) ?? items[0] ?? null;
  });
  protected readonly activePart = computed<ConfigPart | null>(() => {
    const parts = this.view().parts;
    return parts.find((p) => p.key === this.partKey()) ?? parts[0] ?? null;
  });
  protected readonly canWriteRoot = computed(() => this.editable() && this.view().rootEditable);
  protected readonly counts = computed<Record<Filter, number>>(() => {
    const i = this.item();
    const p = this.activePart();
    const rows = i && p ? this.searched(i, p) : [];
    return {
      ALL: rows.length,
      ACTIVE: rows.filter((r) => r.status === 'ACTIVE').length,
      FUTURE: rows.filter((r) => r.status === 'FUTURE').length,
      EXPIRED: rows.filter((r) => r.status === 'EXPIRED').length,
    };
  });

  protected titleOf(i: ConfigRow): string {
    const parts = this.def().titleColumns.map((json) => {
      const column = this.view().root.columns.find((c) => c.json === json);
      return column ? this.display()(column, i[json]) : '';
    }).filter((t) => t && t !== '—');
    return parts.length ? parts.join(' · ') : `${this.def().itemName} ${i.id}`;
  }

  protected partTitle(p: ConfigPart) {
    return this.def().partTitles[p.key] ?? columnLabel(p.key);
  }

  protected columnsOf(p: ConfigPart) {
    return p.columns;
  }

  protected rowsOf(i: ConfigRow, p: ConfigPart): ConfigRow[] {
    const rows = i[p.key];
    return Array.isArray(rows) ? (rows as ConfigRow[]) : [];
  }

  protected shown(i: ConfigRow, p: ConfigPart) {
    const f = this.filter();
    return this.searched(i, p).filter((r) => f === 'ALL' || r.status === f);
  }

  private searched(i: ConfigRow, p: ConfigPart) {
    const q = this.search().trim().toLowerCase();
    if (!q) return this.rowsOf(i, p);
    return this.rowsOf(i, p).filter((r) => p.columns.some((c) => this.display()(c, r[c.json]).toLowerCase().includes(q)));
  }

  /** Choosing another row opens its first part again. */
  protected pickItem(id: number) {
    this.partKey.set(null);
    this.select.emit(id);
  }

  protected canChange(p: ConfigPart, r: ConfigRow) {
    return p.changeable && (!p.dated || (r.endDate ?? '') >= this.planYearStart());
  }
  protected canEnd(p: ConfigPart, r: ConfigRow) {
    return p.dated && (r.effectiveDate ?? '') < this.planYearStart() && (r.endDate ?? '') >= this.planYearStart();
  }
  protected canDelete(p: ConfigPart, r: ConfigRow) {
    return !p.dated || (r.effectiveDate ?? '') >= this.planYearStart();
  }

  protected onSearch(event: Event) {
    this.search.set((event.target as HTMLInputElement).value);
  }

  protected label(s: RowStatus) { return ROW_STATUS[s].label; }
  protected tone(s: RowStatus) { return ROW_STATUS[s].tone; }

  protected pick(event: Event, part: ConfigPart, parentId: number) {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (file) this.upload.emit({ part, parentId, file });
  }
}
