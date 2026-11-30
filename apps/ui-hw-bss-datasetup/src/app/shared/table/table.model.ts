/**
 * The read-only table: columns, rows and the column-header filters (text "contains", or a list of values).
 * Pure functions only, so the grid component holds just its UI state.
 */
export type FilterKind = 'text' | 'values';
/** text = plain; code = monospace identifier; tags = a list shown as small tags. */
export type CellKind = 'text' | 'code' | 'tags';
export type CellValue = string | readonly string[];

export interface GridColumn {
  key: string;
  label: string;
  cell?: CellKind;
  /** No filter when absent. */
  filter?: FilterKind;
}

export type GridRow = { readonly id: string; readonly cells: Readonly<Record<string, CellValue>> };

export type ColumnFilter =
  | { kind: 'text'; text: string }
  | { kind: 'values'; values: ReadonlySet<string> };

export type Filters = Readonly<Record<string, ColumnFilter>>;

export interface Sort { key: string; direction: 1 | -1; }

/** Tab of a tabbed table; count is null while the data loads or when it cannot be shown. */
export interface GridTab { id: string; label: string; count: number | null; }

const collator = new Intl.Collator(undefined, { numeric: true, sensitivity: 'base' });

export const cellText = (value: CellValue | undefined): string => (Array.isArray(value) ? value.join(' ') : (value as string | undefined) ?? '');

const cellValues = (value: CellValue | undefined): readonly string[] => (Array.isArray(value) ? value : [(value as string | undefined) ?? '']);

export function isActive(filter: ColumnFilter | undefined): boolean {
  if (!filter) return false;
  return filter.kind === 'text' ? filter.text.trim().length > 0 : filter.values.size > 0;
}

export const anyActive = (filters: Filters) => Object.values(filters).some(isActive);

function passes(row: GridRow, key: string, filter: ColumnFilter): boolean {
  if (!isActive(filter)) return true;
  const value = row.cells[key];
  if (filter.kind === 'text') return cellText(value).toLowerCase().includes(filter.text.trim().toLowerCase());
  return cellValues(value).some((v) => filter.values.has(v));
}

export function applyFilters(rows: readonly GridRow[], filters: Filters): GridRow[] {
  const active = Object.entries(filters).filter(([, f]) => isActive(f));
  return active.length ? rows.filter((r) => active.every(([key, f]) => passes(r, key, f))) : [...rows];
}

export function sortRows(rows: readonly GridRow[], sort: Sort | null): GridRow[] {
  if (!sort) return [...rows];
  return [...rows].sort((a, b) => collator.compare(cellText(a.cells[sort.key]), cellText(b.cells[sort.key])) * sort.direction);
}

/** The distinct values of a column across all rows of the tab, for its value-list filter. */
export function distinctValues(rows: readonly GridRow[], key: string): string[] {
  const values = new Set<string>();
  rows.forEach((r) => cellValues(r.cells[key]).forEach((v) => values.add(v)));
  return [...values].sort(collator.compare);
}
