import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatBadgeModule } from '@angular/material/badge';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router } from '@angular/router';
import { EMPTY, catchError, exhaustMap, timer } from 'rxjs';
import { StaffInbox, StaffNotification, StaffNotificationType } from '../../core/api/models';
import { NotificationsApi } from '../../core/api/notifications.api';

export const BELL_REFRESH_MS = 10000;

const ICONS: Record<StaffNotificationType, { icon: string; tone: string }> = {
  NEW_INSPECTION: { icon: 'directions_car', tone: 'primary' },
  INSPECTION_COMPLETED: { icon: 'fact_check', tone: 'warning' },
  WORKS_APPROVED: { icon: 'task_alt', tone: 'success' },
  REPAIR_DECLINED: { icon: 'block', tone: 'danger' },
  PARTS_MISSING: { icon: 'report', tone: 'danger' },
  PARTS_ARRIVED: { icon: 'inventory', tone: 'success' },
  CAR_READY: { icon: 'garage', tone: 'success' },
  INVOICE_PAID: { icon: 'payments', tone: 'success' },
  SUPPLIER_ORDER_PLACED: { icon: 'local_shipping', tone: 'primary' },
  SUPPLIER_ORDER_DELIVERED: { icon: 'inventory_2', tone: 'success' },
};

export function timeAgo(value: string, now: number): string {
  const seconds = Math.max(0, Math.round((now - Date.parse(value)) / 1000));
  if (seconds < 60) {
    return 'just now';
  }
  const minutes = Math.round(seconds / 60);
  if (minutes < 60) {
    return `${minutes} min ago`;
  }
  const hours = Math.round(minutes / 60);
  if (hours < 24) {
    return `${hours} h ago`;
  }
  return `${Math.round(hours / 24)} d ago`;
}

export function freshItems(items: StaffNotification[], lastSeenId: number | null): StaffNotification[] {
  return lastSeenId === null ? [] : items.filter((item) => item.unread && item.id > lastSeenId);
}

@Component({
  selector: 'app-notification-bell',
  imports: [MatBadgeModule, MatButtonModule, MatIconModule, MatMenuModule, MatTooltipModule],
  template: `
    <button
      mat-icon-button
      class="bell"
      [matMenuTriggerFor]="menu"
      (menuOpened)="opened()"
      (menuClosed)="closed()"
      [matBadge]="unread() > 0 ? (unread() > 99 ? '99+' : unread()) : null"
      [attr.aria-label]="unread() > 0 ? unread() + ' new notifications' : 'Notifications'"
      matTooltip="Notifications"
    >
      <mat-icon>{{ unread() > 0 ? 'notifications_active' : 'notifications' }}</mat-icon>
    </button>
    <mat-menu #menu="matMenu" xPosition="before" class="bell-menu">
      <div class="bell-head" (click)="$event.stopPropagation()" (keydown)="$event.stopPropagation()">
        <strong>Notifications</strong>
        @if (unread() > 0) {
          <span class="badge badge-danger">{{ unread() }} new</span>
        }
      </div>
      @for (item of items(); track item.id) {
        <button mat-menu-item class="bell-item" [class.unread]="item.unread" (click)="open(item)">
          <span [class]="'bell-icon tone-' + icon(item).tone">
            <mat-icon>{{ icon(item).icon }}</mat-icon>
          </span>
          <span class="bell-text">
            <strong>{{ item.title }}</strong>
            @if (item.message) {
              <small>{{ item.message }}</small>
            }
            <small class="bell-time">{{ ago(item.createdAt) }}</small>
          </span>
          @if (item.unread) {
            <span class="dot" aria-label="Unread"></span>
          }
        </button>
      } @empty {
        <div class="bell-empty" (click)="$event.stopPropagation()" (keydown)="$event.stopPropagation()">
          <mat-icon>notifications_none</mat-icon>
          No notifications yet
        </div>
      }
    </mat-menu>
  `,
  styles: `
    .bell mat-icon {
      color: var(--app-text-muted);
    }
  `,
})
export class NotificationBell {
  private readonly api = inject(NotificationsApi);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);
  private readonly destroyRef = inject(DestroyRef);

  private readonly inbox = signal<StaffInbox | null>(null);
  private readonly now = signal(Date.now());
  private lastSeenId: number | null = null;
  private menuOpen = false;

  protected readonly items = computed(() => this.inbox()?.items ?? []);
  protected readonly unread = computed(() => this.inbox()?.unread ?? 0);

  constructor() {
    timer(0, BELL_REFRESH_MS)
      .pipe(
        exhaustMap(() => this.api.staffInbox().pipe(catchError(() => EMPTY))),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((inbox) => this.update(inbox));
  }

  protected icon(item: StaffNotification): { icon: string; tone: string } {
    return ICONS[item.type] ?? { icon: 'notifications', tone: 'primary' };
  }

  protected ago(value: string): string {
    return timeAgo(value, this.now());
  }

  protected opened(): void {
    this.menuOpen = true;
    this.now.set(Date.now());
  }

  protected closed(): void {
    this.menuOpen = false;
    if (this.unread() > 0) {
      this.api
        .markStaffRead()
        .pipe(catchError(() => EMPTY))
        .subscribe((inbox) => this.update(inbox));
    }
  }

  protected open(item: StaffNotification): void {
    if (item.link) {
      void this.router.navigateByUrl(item.link);
    }
  }

  private update(inbox: StaffInbox): void {
    const fresh = this.menuOpen ? [] : freshItems(inbox.items, this.lastSeenId);
    this.lastSeenId = Math.max(this.lastSeenId ?? 0, ...inbox.items.map((item) => item.id));
    this.inbox.set(inbox);
    this.now.set(Date.now());
    if (fresh.length > 0) {
      this.toast(fresh);
    }
  }

  private toast(fresh: StaffNotification[]): void {
    const newest = fresh[0];
    const more = fresh.length > 1 ? ` (+${fresh.length - 1} more)` : '';
    const detail = newest.message ? ` - ${newest.message.split('. ')[0].replace(/\.$/, '')}` : '';
    this.snackBar
      .open(`${newest.title}${detail}${more}`, newest.link ? 'Open' : 'OK', {
        duration: 6000,
        horizontalPosition: 'end',
        verticalPosition: 'top',
        panelClass: 'snack-info',
      })
      .onAction()
      .subscribe(() => this.open(newest));
  }
}
