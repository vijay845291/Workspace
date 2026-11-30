import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, finalize, throwError } from 'rxjs';
import { BACKGROUND, SILENT } from './http-context';
import { Loading } from './loading';
import { Problem } from './models';
import { Session } from './session';
import { Toasts } from './toast';

/** Adds the caller identity the local backend expects. */
export const identityInterceptor: HttpInterceptorFn = (req, next) => {
  const user = inject(Session).user();
  return next(req.clone({ setHeaders: { 'X-User-Id': user.id, 'X-User-Role': user.role } }));
};

/** Tracks user-started requests for the loading bar; background polling is left out. */
export const loadingInterceptor: HttpInterceptorFn = (req, next) => {
  if (req.context.get(BACKGROUND)) return next(req);
  const loading = inject(Loading);
  loading.start();
  return next(req).pipe(finalize(() => loading.stop()));
};

/**
 * Shows RFC 7807 problems as toasts. Exit-check failures (422 with checks) are left to the caller,
 * which shows the failed checks in place.
 */
export const problemInterceptor: HttpInterceptorFn = (req, next) => {
  const toasts = inject(Toasts);
  return next(req).pipe(
    catchError((err: HttpErrorResponse) => {
      const problem = (err.error ?? {}) as Problem;
      if (!req.context.get(SILENT) && !(err.status === 422 && problem.checks)) {
        toasts.error(problem.title ?? `Request failed (${err.status || 'network'})`, describe(problem, err));
      }
      return throwError(() => err);
    }),
  );
};

export function describe(problem: Problem, err?: HttpErrorResponse): string {
  if (problem.errors) return Object.values(problem.errors).join(' · ');
  if (problem.detail) return problem.detail + (problem.plans ? ` (${problem.plans.join(', ')})` : '');
  if (err && err.status === 0) return 'The service cannot be reached. Is the backend running?';
  return err?.message ?? '';
}
