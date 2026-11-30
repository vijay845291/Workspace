import { Directive, TemplateRef, inject, input } from '@angular/core';
import { CellValue, Filters, GridColumn, GridRow, Sort, applyFilters, sortRows } from './table.model';

/**
 * Cells of the work grid: those of the read-only grid, plus
 * chip = a status chip whose tone comes from the row; long = one line cut with an ellipsis (full text on hover);
 * template = a cell the page draws with an `appCell` template.
 */
export type WorkCellKind = NonNullable<GridColumn['cell']> | 'chip' | 'long' | 'template';

export type WorkColumn = Omit<GridColumn, 'cell'> & {
  cell?: WorkCellKind;
  /** Header sort button; on by default. */
  sortable?: boolean;
  /** The label is read by screen readers only (an actions column). */
  hiddenLabel?: boolean;
  /** Long content wraps onto more lines instead of widening the table. */
  wrap?: boolean;
};

/** A grid row; `tones` gives the chip colour of chip cells by column key. */
export type WorkRow = GridRow & { readonly tones?: Readonly<Record<string, string>> };

/** A filter outside the column headers (for example a rule of the blocker panel), shown as a removable chip. */
export interface OuterChip { key: string; label: string; }

/** The rows a filtered, sorted work grid shows; the owner of the grid state computes them once. */
export function visibleRows<R extends GridRow>(rows: readonly R[], filters: Filters, sort: Sort | null): R[] {
  return sortRows(applyFilters(rows, filters), sort) as R[];
}

/** "(none)" for an empty value list cell, so blanks can be filtered by name. */
export const orNone = (value: string | null | undefined): CellValue => value || '(none)';

/** Template of one cell: `<ng-template appCell="carrier" let-id>…</ng-template>`; the context is the row id. */
@Directive({ selector: 'ng-template[appCell]' })
export class WorkCell {
  readonly key = input.required<string>({ alias: 'appCell' });
  readonly template = inject<TemplateRef<{ $implicit: string }>>(TemplateRef);

  static ngTemplateContextGuard(_dir: WorkCell, ctx: unknown): ctx is { $implicit: string } {
    return true;
  }
}

/** Detail of an expanded row, drawn under it across all columns: `<ng-template appRowDetail let-id>…</ng-template>`. */
@Directive({ selector: 'ng-template[appRowDetail]' })
export class WorkRowDetail {
  readonly template = inject<TemplateRef<{ $implicit: string }>>(TemplateRef);

  static ngTemplateContextGuard(_dir: WorkRowDetail, ctx: unknown): ctx is { $implicit: string } {
    return true;
  }
}
