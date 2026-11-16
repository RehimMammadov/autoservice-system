import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatPaginatorModule } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router } from '@angular/router';
import { Subject, debounceTime, distinctUntilChanged, map, skip } from 'rxjs';
import { ClientNotification, NotificationStatus } from '../../../core/api/models';
import { MAILPIT_URL, NotificationsApi } from '../../../core/api/notifications.api';
import { remote } from '../../../core/api/remote';
import { errorMessage } from '../../../core/http/problem';
import { LiveBoardService } from '../../../core/live/live-board.service';
import { StatusView, humanize } from '../../../core/ui/labels';
import { Notifier } from '../../../core/ui/notifier';

export const NOTIFICATIONS_PAGE_SIZE = 20;

type Tab = 'all' | NotificationStatus;

const STATUS: Record<NotificationStatus, StatusView> = {
  PENDING: { label: 'Pending', tone: 'warning' },
  SENT: { label: 'Sent', tone: 'success' },
  FAILED: { label: 'Failed', tone: 'danger' },
  SKIPPED: { label: 'Skipped', tone: 'neutral' },
};

const CHANNEL_ICON: Record<string, string> = { EMAIL: 'mail', SMS: 'sms', NONE: 'block' };

export function matchesNotification(notification: ClientNotification, query: string): boolean {
  if (!query) {
    return true;
  }
  return [
    `#${notification.visitId}`,
    notification.plateNumber ?? '',
    notification.recipient ?? '',
    notification.subject,
    notification.type,
  ].some((value) => value.toLowerCase().includes(query));
}

@Component({
  selector: 'app-notifications',
  imports: [DatePipe, MatButtonModule, MatIconModule, MatPaginatorModule, MatProgressSpinnerModule, MatTooltipModule],
  templateUrl: './notifications.html',
  styleUrl: './notifications.scss',
})
export class NotificationsPage {
  private readonly api = inject(NotificationsApi);
  private readonly notifier = inject(Notifier);
  private readonly router = inject(Router);
  private readonly reload$ = new Subject<void>();

  readonly visit = input<string>();

  protected readonly mailpitUrl = MAILPIT_URL;
  protected readonly humanize = humanize;
  protected readonly channelIcon = CHANNEL_ICON;
  protected readonly pageSize = NOTIFICATIONS_PAGE_SIZE;
  protected readonly tabs: { key: Tab; label: string }[] = [
    { key: 'all', label: 'All' },
    { key: 'SENT', label: 'Sent' },
    { key: 'PENDING', label: 'Pending' },
    { key: 'FAILED', label: 'Failed' },
    { key: 'SKIPPED', label: 'Skipped' },
  ];
  protected readonly activeTab = signal<Tab>('all');
  protected readonly search = signal('');
  protected readonly pageIndex = signal(0);
  protected readonly expanded = signal<number | null>(null);
  protected readonly busy = signal<number | null>(null);

  protected readonly visitId = computed(() => {
    const value = Number(this.visit());
    return Number.isInteger(value) && value > 0 ? value : null;
  });

  private readonly query = toSignal(
    toObservable(this.search).pipe(
      debounceTime(250),
      map((value) => value.trim().toLowerCase()),
      distinctUntilChanged(),
    ),
    { initialValue: '' },
  );

  protected readonly notifications = remote(() => this.api.notifications(this.visitId()), this.reload$);

  private readonly all = computed(() => {
    const state = this.notifications();
    return state.state === 'ready' ? state.data : [];
  });

  protected readonly counts = computed(() => {
    const counts: Record<Tab, number> = { all: 0, SENT: 0, PENDING: 0, FAILED: 0, SKIPPED: 0 };
    for (const notification of this.all()) {
      counts.all++;
      counts[notification.status]++;
    }
    return counts;
  });

  private readonly filtered = computed(() => {
    const tab = this.activeTab();
    const query = this.query();
    return this.all()
      .filter((notification) => tab === 'all' || notification.status === tab)
      .filter((notification) => matchesNotification(notification, query));
  });

  protected readonly total = computed(() => this.filtered().length);

  protected readonly rows = computed(() => {
    const start = this.pageIndex() * NOTIFICATIONS_PAGE_SIZE;
    return this.filtered()
      .slice(start, start + NOTIFICATIONS_PAGE_SIZE)
      .map((notification) => ({
        notification,
        status: STATUS[notification.status],
        lines: notification.body.split('\n'),
      }));
  });

  constructor() {
    effect(() => {
      this.activeTab();
      this.query();
      this.visitId();
      this.pageIndex.set(0);
    });
    toObservable(this.visitId)
      .pipe(skip(1), takeUntilDestroyed())
      .subscribe(() => this.reload$.next());
    inject(LiveBoardService)
      .counter$.pipe(skip(1), debounceTime(1500), takeUntilDestroyed())
      .subscribe(() => this.reload$.next());
  }

  protected toggle(id: number): void {
    this.expanded.update((current) => (current === id ? null : id));
  }

  protected clearVisit(): void {
    void this.router.navigate([], { queryParams: { visit: null }, queryParamsHandling: 'merge' });
  }

  protected retry(notification: ClientNotification): void {
    this.busy.set(notification.id);
    this.api.retry(notification.id).subscribe({
      next: () => {
        this.busy.set(null);
        this.notifier.success(`Notification #${notification.id} queued again`);
        this.reload$.next();
      },
      error: (error: HttpErrorResponse) => {
        this.busy.set(null);
        this.notifier.error(errorMessage(error));
      },
    });
  }

  protected reload(): void {
    this.reload$.next();
  }
}
