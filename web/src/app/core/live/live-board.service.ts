import { HttpClient } from '@angular/common/http';
import { DestroyRef, Injectable, effect, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RxStomp, RxStompState } from '@stomp/rx-stomp';
import {
  BehaviorSubject,
  EMPTY,
  Observable,
  auditTime,
  catchError,
  combineLatest,
  distinctUntilChanged,
  filter,
  map,
  merge,
  shareReplay,
  switchMap,
} from 'rxjs';
import { Bay, CarsCounter, WaitingQueue } from '../api/models';
import { AuthService } from '../auth/auth.service';

export type LiveConnection = 'connecting' | 'live' | 'offline';

export interface LiveBoard {
  bays: Bay[];
  counter: CarsCounter;
  queue: WaitingQueue;
}

export const LIVE_TOPICS = {
  baysSnapshot: '/app/bays',
  counterSnapshot: '/app/cars-in-service',
  bays: '/topic/bays',
  counter: '/topic/cars-in-service',
} as const;

const isPresent = <T>(value: T | null): value is T => value !== null;

export function socketUrl(token: string, location: Pick<Location, 'protocol' | 'host'> = window.location): string {
  const scheme = location.protocol === 'https:' ? 'wss:' : 'ws:';
  return `${scheme}//${location.host}/ws?access_token=${encodeURIComponent(token)}`;
}

@Injectable({ providedIn: 'root' })
export class LiveBoardService {
  private readonly auth = inject(AuthService);
  private readonly http = inject(HttpClient);
  private readonly stomp = new RxStomp();

  private readonly bays = new BehaviorSubject<Bay[] | null>(null);
  private readonly counter = new BehaviorSubject<CarsCounter | null>(null);

  readonly bays$ = this.bays.pipe(filter(isPresent));
  readonly counter$ = this.counter.pipe(filter(isPresent));

  readonly connection$: Observable<LiveConnection> = this.stomp.connectionState$.pipe(
    map((state): LiveConnection => {
      if (state === RxStompState.OPEN) {
        return 'live';
      }
      return state === RxStompState.CONNECTING ? 'connecting' : 'offline';
    }),
    distinctUntilChanged(),
    shareReplay({ bufferSize: 1, refCount: true }),
  );

  readonly queue$: Observable<WaitingQueue> = this.counter$.pipe(
    auditTime(200),
    switchMap(() =>
      this.http.get<WaitingQueue>('/api/reception/queue').pipe(catchError(() => EMPTY)),
    ),
    shareReplay({ bufferSize: 1, refCount: true }),
  );

  readonly board$: Observable<LiveBoard> = combineLatest({
    bays: this.bays$,
    counter: this.counter$,
    queue: this.queue$,
  });

  constructor() {
    this.stomp.configure({
      reconnectDelay: 3000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      beforeConnect: (client) => {
        const token = this.auth.accessToken();
        if (!token) {
          return client.deactivate();
        }
        client.configure({ brokerURL: socketUrl(token) });
        return undefined;
      },
    });

    const destroyRef = inject(DestroyRef);
    merge(this.stomp.watch(LIVE_TOPICS.baysSnapshot), this.stomp.watch(LIVE_TOPICS.bays))
      .pipe(takeUntilDestroyed(destroyRef))
      .subscribe((message) => this.bays.next(JSON.parse(message.body) as Bay[]));
    merge(this.stomp.watch(LIVE_TOPICS.counterSnapshot), this.stomp.watch(LIVE_TOPICS.counter))
      .pipe(takeUntilDestroyed(destroyRef))
      .subscribe((message) => this.counter.next(JSON.parse(message.body) as CarsCounter));

    effect(() => {
      if (this.auth.isLoggedIn()) {
        this.stomp.activate();
      } else {
        void this.stomp.deactivate();
        this.bays.next(null);
        this.counter.next(null);
      }
    });
    destroyRef.onDestroy(() => void this.stomp.deactivate());
  }
}
