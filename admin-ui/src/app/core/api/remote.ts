import { Signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { Observable, catchError, map, of, startWith, switchMap } from 'rxjs';

export type Remote<T> = { state: 'loading' } | { state: 'ready'; data: T } | { state: 'error' };

export function remote<T>(source: () => Observable<T>, reload$: Observable<unknown>): Signal<Remote<T>> {
  return toSignal(
    reload$.pipe(
      startWith(null),
      switchMap(() =>
        source().pipe(
          map((data): Remote<T> => ({ state: 'ready', data })),
          catchError(() => of<Remote<T>>({ state: 'error' })),
          startWith<Remote<T>>({ state: 'loading' }),
        ),
      ),
    ),
    { requireSync: true },
  );
}
