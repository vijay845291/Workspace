import { Observable, catchError, map, of, startWith } from 'rxjs';

/** State of data a screen reads; problemInterceptor has already shown a failure to the user. */
export type Load<T> =
  | { state: 'idle' }
  | { state: 'loading' }
  | { state: 'ready'; data: T }
  | { state: 'failed' };

export const IDLE: Load<never> = { state: 'idle' };

/** Emits loading, then ready with the value or failed. */
export function tracked<T>(request: Observable<T>): Observable<Load<T>> {
  return request.pipe(
    map((data): Load<T> => ({ state: 'ready', data })),
    catchError(() => of<Load<T>>({ state: 'failed' })),
    startWith<Load<T>>({ state: 'loading' }),
  );
}

export const dataOf = <T>(load: Load<T>): T | null => (load.state === 'ready' ? load.data : null);
