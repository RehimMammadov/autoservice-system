import { Injectable, inject, signal } from '@angular/core';
import { EMPTY, Subscription, catchError, exhaustMap, timer } from 'rxjs';
import { PartsApi } from './parts.api';

export const PART_REQUEST_REFRESH_MS = 15000;

@Injectable({ providedIn: 'root' })
export class PartRequestCounter {
  private readonly api = inject(PartsApi);
  private subscription: Subscription | null = null;

  readonly open = signal(0);

  start(): void {
    if (this.subscription) {
      return;
    }
    this.subscription = timer(0, PART_REQUEST_REFRESH_MS)
      .pipe(exhaustMap(() => this.api.partRequestCounts().pipe(catchError(() => EMPTY))))
      .subscribe((counts) => this.open.set((counts.NEW ?? 0) + (counts.RECEIVED ?? 0)));
  }

  refresh(): void {
    this.api
      .partRequestCounts()
      .pipe(catchError(() => EMPTY))
      .subscribe((counts) => this.open.set((counts.NEW ?? 0) + (counts.RECEIVED ?? 0)));
  }
}
