import { HttpErrorResponse } from '@angular/common/http';
import { DestroyRef, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Observable } from 'rxjs';

export type Call = <T>(request: Observable<T>, next?: (value: T) => void, error?: (e: HttpErrorResponse) => void) => void;

/**
 * Returns a function that subscribes to a request for as long as the calling injector lives (N6).
 * problemInterceptor has already shown any failure to the user, so without an error callback a failure only ends the call.
 */
export function calls(): Call {
  const destroyRef = inject(DestroyRef);
  return (request, next, error) => {
    request.pipe(takeUntilDestroyed(destroyRef)).subscribe({ next, error: error ?? shownByInterceptor });
  };
}

const shownByInterceptor = () => undefined;
