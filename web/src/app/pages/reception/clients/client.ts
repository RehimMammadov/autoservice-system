import { CurrencyPipe, DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, input, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router, RouterLink } from '@angular/router';
import { Observable, Subject, catchError, filter, map, merge, of, startWith, switchMap } from 'rxjs';
import { BillingApi } from '../../../core/api/billing.api';
import { DiagnosticsApi } from '../../../core/api/diagnostics.api';
import {
  ApprovalStatus,
  BillingDocument,
  BonusAccount,
  BonusOperation,
  Car,
  Client,
  ClientHistory,
  ClientNotification,
  NotificationStatus,
  VisitDetails,
  VisitWorks,
} from '../../../core/api/models';
import { MAILPIT_URL, NotificationsApi } from '../../../core/api/notifications.api';
import { ReceptionApi } from '../../../core/api/reception.api';
import { Remote } from '../../../core/api/remote';
import { StatusView, avatarColor, humanize, initials, statusView } from '../../../core/ui/labels';
import { Notifier } from '../../../core/ui/notifier';
import { PaymentDialog, PaymentDialogData } from '../../billing/payment-dialog';
import { EditClientDialog } from './edit-client-dialog';

const NOTIFICATION_STATUS: Record<NotificationStatus, StatusView> = {
  PENDING: { label: 'Pending', tone: 'warning' },
  SENT: { label: 'Sent', tone: 'success' },
  FAILED: { label: 'Failed', tone: 'danger' },
  SKIPPED: { label: 'Skipped', tone: 'neutral' },
};

export type ClientTab = 'cars' | 'history' | 'invoices' | 'bonuses' | 'notifications';

export const BONUS_OPERATION_VIEW: Record<BonusOperation, { label: string; tone: string; sign: string }> = {
  EARNED: { label: 'Earned', tone: 'success', sign: '+' },
  SPENT: { label: 'Spent', tone: 'primary', sign: '-' },
  RETURNED: { label: 'Returned', tone: 'neutral', sign: '+' },
};

export interface InvoiceTotals {
  total: number;
  paid: number;
  due: number;
  currency: string;
}

export function invoiceTotals(invoices: BillingDocument[]): InvoiceTotals {
  const round = (value: number) => Math.round(value * 100) / 100;
  return {
    total: round(invoices.reduce((sum, invoice) => sum + invoice.total, 0)),
    paid: round(invoices.reduce((sum, invoice) => sum + invoice.paidAmount, 0)),
    due: round(invoices.reduce((sum, invoice) => sum + invoice.amountDue, 0)),
    currency: invoices[0]?.currency ?? 'AZN',
  };
}

export function approvalMark(approval: ApprovalStatus): { icon: string; tone: string; label: string } {
  switch (approval) {
    case 'APPROVED':
      return { icon: 'check_circle', tone: 'success', label: 'Done' };
    case 'REJECTED':
      return { icon: 'cancel', tone: 'danger', label: 'Rejected by client' };
    default:
      return { icon: 'schedule', tone: 'warning', label: 'Waiting for decision' };
  }
}

function load<T>(source: Observable<T>): Observable<Remote<T>> {
  return source.pipe(
    map((data): Remote<T> => ({ state: 'ready', data })),
    catchError(() => of<Remote<T>>({ state: 'error' })),
  );
}

@Component({
  selector: 'app-client',
  imports: [
    CurrencyPipe,
    DatePipe,
    DecimalPipe,
    RouterLink,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
    MatTooltipModule,
  ],
  templateUrl: './client.html',
  styleUrl: './client.scss',
})
export class ClientPage {
  private readonly reception = inject(ReceptionApi);
  private readonly billing = inject(BillingApi);
  private readonly diagnostics = inject(DiagnosticsApi);
  private readonly notifications = inject(NotificationsApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  private readonly router = inject(Router);

  readonly id = input.required<string>();

  private readonly clientId = computed(() => Number(this.id()));
  private readonly reloadHistory$ = new Subject<void>();
  private readonly reloadInvoices$ = new Subject<void>();

  protected readonly humanize = humanize;
  protected readonly statusView = statusView;
  protected readonly approvalMark = approvalMark;
  protected readonly mailpitUrl = MAILPIT_URL;
  protected readonly tab = signal<ClientTab>('history');
  protected readonly opening = signal<number | null>(null);
  private readonly toggledVisits = signal<ReadonlySet<number>>(new Set());

  protected readonly history = toSignal(
    toObservable(this.clientId).pipe(
      switchMap((id) =>
        this.reloadHistory$.pipe(
          startWith(null),
          switchMap(() => load(this.reception.clientHistory(id))),
          startWith<Remote<ClientHistory>>({ state: 'loading' }),
        ),
      ),
    ),
    { initialValue: { state: 'loading' } as Remote<ClientHistory> },
  );

  protected readonly invoices = toSignal(
    toObservable(this.clientId).pipe(
      switchMap((id) =>
        merge(this.reloadInvoices$, this.reloadHistory$).pipe(
          startWith(null),
          switchMap(() => load(this.billing.clientInvoices(id))),
          startWith<Remote<BillingDocument[]>>({ state: 'loading' }),
        ),
      ),
    ),
    { initialValue: { state: 'loading' } as Remote<BillingDocument[]> },
  );

  protected readonly bonuses = toSignal(
    toObservable(this.clientId).pipe(
      switchMap((id) =>
        merge(this.reloadInvoices$, this.reloadHistory$).pipe(
          startWith(null),
          switchMap(() => load(this.billing.bonuses(id))),
          startWith<Remote<BonusAccount>>({ state: 'loading' }),
        ),
      ),
    ),
    { initialValue: { state: 'loading' } as Remote<BonusAccount> },
  );

  protected readonly bonusAccount = computed(() => {
    const bonuses = this.bonuses();
    return bonuses.state === 'ready' ? bonuses.data : null;
  });

  protected readonly bonusOperation = BONUS_OPERATION_VIEW;

  protected readonly sentNotifications = toSignal(
    toObservable(this.clientId).pipe(
      switchMap((id) =>
        load(this.notifications.clientNotifications(id)).pipe(
          startWith<Remote<ClientNotification[]>>({ state: 'loading' }),
        ),
      ),
    ),
    { initialValue: { state: 'loading' } as Remote<ClientNotification[]> },
  );

  private readonly visitIds = computed(() => {
    const history = this.history();
    return history.state === 'ready' ? history.data.visits.map((visit) => visit.id) : [];
  });

  private readonly works = toSignal(
    toObservable(this.visitIds).pipe(
      switchMap((ids) =>
        ids.length === 0
          ? of<Remote<VisitWorks[]>>({ state: 'ready', data: [] })
          : load(this.diagnostics.visitWorks(ids)).pipe(
              startWith<Remote<VisitWorks[]>>({ state: 'loading' }),
            ),
      ),
    ),
    { initialValue: { state: 'loading' } as Remote<VisitWorks[]> },
  );

  protected readonly worksLoading = computed(() => this.works().state === 'loading');
  protected readonly worksFailed = computed(() => this.works().state === 'error');

  private readonly worksByVisit = computed(() => {
    const works = this.works();
    const result = new Map<number, VisitWorks>();
    if (works.state === 'ready') {
      for (const item of works.data) {
        result.set(item.visitId, item);
      }
    }
    return result;
  });

  private readonly invoiceList = computed(() => {
    const invoices = this.invoices();
    return invoices.state === 'ready' ? invoices.data : [];
  });

  private readonly invoiceByVisit = computed(() => {
    const result = new Map<number, BillingDocument>();
    for (const invoice of this.invoiceList()) {
      result.set(invoice.visitId, invoice);
    }
    return result;
  });

  protected readonly client = computed(() => {
    const history = this.history();
    return history.state === 'ready' ? history.data.client : null;
  });

  protected readonly avatar = computed(() => {
    const name = this.client()?.fullName;
    return { text: initials(name), color: avatarColor(name) };
  });

  protected readonly cars = computed(() => {
    const history = this.history();
    if (history.state !== 'ready') {
      return [];
    }
    return history.data.cars.map((car) => {
      const visits = history.data.visits.filter((visit) => visit.carId === car.id && visit.status !== 'CANCELLED');
      return {
        car,
        visits: visits.length,
        lastVisitAt: visits[0]?.arrivedAt ?? null,
        owned: car.ownerId === history.data.client.id,
      };
    });
  });

  protected readonly visits = computed(() => {
    const history = this.history();
    if (history.state !== 'ready') {
      return [];
    }
    const works = this.worksByVisit();
    const invoices = this.invoiceByVisit();
    const toggled = this.toggledVisits();
    return history.data.visits.map((visit, index) => {
      const inspection = works.get(visit.id) ?? null;
      return {
        visit,
        open: (index === 0) !== toggled.has(visit.id),
        badge: statusView(visit.status),
        inspection,
        faults: (inspection?.faults ?? []).map((fault) => ({ fault, mark: approvalMark(fault.approval) })),
        invoice: invoices.get(visit.id) ?? null,
      };
    });
  });

  protected readonly invoiceRows = computed(() =>
    [...this.invoiceList()]
      .sort((a, b) => Date.parse(b.issuedAt) - Date.parse(a.issuedAt))
      .map((invoice) => ({ invoice, badge: statusView(invoice.status) })),
  );

  protected readonly totals = computed(() => invoiceTotals(this.invoiceList()));

  protected readonly notificationRows = computed(() => {
    const notifications = this.sentNotifications();
    return notifications.state === 'ready'
      ? notifications.data.map((notification) => ({ notification, badge: NOTIFICATION_STATUS[notification.status] }))
      : [];
  });

  protected readonly counts = computed(() => {
    const notifications = this.sentNotifications();
    return {
      cars: this.cars().length,
      history: this.visits().length,
      invoices: this.invoiceList().length,
      bonuses: this.bonusAccount()?.transactions.length ?? 0,
      notifications: notifications.state === 'ready' ? notifications.data.length : 0,
    };
  });

  protected readonly tabs: { key: ClientTab; label: string; icon: string }[] = [
    { key: 'history', label: 'Service history', icon: 'history' },
    { key: 'cars', label: 'Cars', icon: 'directions_car' },
    { key: 'invoices', label: 'Invoices', icon: 'receipt_long' },
    { key: 'bonuses', label: 'Bonuses', icon: 'redeem' },
    { key: 'notifications', label: 'Notifications', icon: 'notifications' },
  ];

  protected edit(client: Client): void {
    this.dialog
      .open<EditClientDialog, Client, Client>(EditClientDialog, {
        data: client,
        width: '480px',
        maxWidth: 'calc(100vw - 32px)',
      })
      .afterClosed()
      .pipe(filter((updated): updated is Client => updated !== undefined))
      .subscribe((updated) => {
        this.notifier.success(`${updated.fullName}: contact saved`);
        this.reloadHistory$.next();
      });
  }

  protected toggleVisit(visitId: number): void {
    this.toggledVisits.update((current) => {
      const next = new Set(current);
      if (!next.delete(visitId)) {
        next.add(visitId);
      }
      return next;
    });
  }

  protected openCar(car: Car): void {
    void this.router.navigate(['/reception/cars', car.plateNumber ?? car.vin]);
  }

  protected openInspection(visit: VisitDetails): void {
    void this.router.navigate(['/diagnostics/visits', visit.id]);
  }

  protected pay(invoice: BillingDocument): void {
    this.dialog
      .open<PaymentDialog, PaymentDialogData, BillingDocument>(PaymentDialog, {
        data: { document: invoice, prepayment: false, maxAmount: invoice.amountDue },
        width: '480px',
        maxWidth: 'calc(100vw - 32px)',
      })
      .afterClosed()
      .pipe(filter((updated): updated is BillingDocument => updated !== undefined))
      .subscribe((updated) => {
        this.notifier.success(`${updated.number}: ${statusView(updated.status).label}`);
        this.reloadInvoices$.next();
      });
  }

  protected openPdf(invoice: BillingDocument): void {
    const target = window.open('', '_blank');
    this.opening.set(invoice.id);
    this.billing
      .pdf('invoices', invoice.visitId)
      .pipe(map((blob) => URL.createObjectURL(blob)))
      .subscribe({
        next: (url) => {
          this.opening.set(null);
          if (target) {
            target.location.href = url;
          } else {
            window.location.assign(url);
          }
          setTimeout(() => URL.revokeObjectURL(url), 60000);
        },
        error: () => {
          this.opening.set(null);
          target?.close();
        },
      });
  }

  protected reload(): void {
    this.reloadHistory$.next();
  }
}
