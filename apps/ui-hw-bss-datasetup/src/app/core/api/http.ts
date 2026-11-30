import { HttpParams } from '@angular/common/http';
import { Observable, forkJoin, map, of, switchMap } from 'rxjs';
import { Page } from '../models';

export type QueryParams = Record<string, string | number | boolean | null | undefined>;

/** Query parameters without empty values. */
export function toParams(query: QueryParams = {}): HttpParams {
  let params = new HttpParams();
  Object.entries(query).forEach(([key, value]) => {
    if (value !== null && value !== undefined && value !== '') params = params.set(key, String(value));
  });
  return params;
}

/** The contract's largest page. */
export const MAX_PAGE = 1000;

/**
 * Every page of a paged read as one list, in page order. The first page says how many follow;
 * the rest are read together, so a list of n pages costs two round trips.
 */
export function allPages<T>(read: (page: number) => Observable<Page<T>>): Observable<T[]> {
  return read(0).pipe(switchMap((first) => {
    const rest = Array.from({ length: Math.max(0, first.page.totalPages - 1) }, (_, i) => read(i + 1));
    return rest.length ? forkJoin(rest).pipe(map((pages) => [first, ...pages].flatMap((p) => p.content))) : of(first.content);
  }));
}

export function csvForm(file: File): FormData {
  const form = new FormData();
  form.append('file', file);
  return form;
}
