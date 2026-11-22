import { CurrencyPipe, DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, input, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import {
  Subject,
  catchError,
  debounceTime,
  distinctUntilChanged,
  filter,
  map,
  of,
  startWith,
  switchMap,
} from 'rxjs';
import { BillingApi, DocumentKind } from '../../../core/api/billing.api';
import { BillingDocument, DocumentStatus } from '../../../core/api/models';
import { Remote } from '../../../core/api/remote';
import { avatarColor, initials, statusView } from '../../../core/ui/labels';
import { Notifier } from '../../../core/ui/notifier';
import { canChangeBonus } from '../bonus';
import { BonusDialog, BonusDialogData } from '../bonus-dialog';
import { PaymentDialog, PaymentDialogData } from '../payment-dialog';

interface DocumentTab {
  key: string;
  label: string;
  statuses: DocumentStatus[] | null;
}

const TABS: Record<DocumentKind, DocumentTab[]> = {
  invoices: [
    { key: 'due', label: 'To be paid', statuses: ['UNPAID', 'PARTIALLY_PAID'] },
    { key: 'paid', label: 'Paid', statuses: ['PAID'] },
    { key: 'all', label: 'All', statuses: null },
  ],
  estimates: [
    { key: 'issued', label: 'Issued', statuses: ['ISSUED'] },
    { key: 'prepaid', label: 'Prepaid', statuses: ['PREPAID'] },
    { key: 'all', label: 'All', statuses: null },
  ],
};

export function prepaymentLeft(document: BillingDocument): number {
  return Math.max(0, Math.round((document.prepaymentRequired - document.prepaidAmount) * 100) / 100);
}

@Component({
  selector: 'app-billing-documents',
  imports: [
    CurrencyPipe,
    DatePipe,
    DecimalPipe,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
    MatTooltipModule,
  ],
  templateUrl: './documents.html',
  styles: `
    .earned {
      color: var(--app-success);
    }

    .bonus-on {
      color: var(--app-success);
    }
  `,
})
export class DocumentsPage {
  private readonly api = inject(BillingApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  private readonly reload$ = new Subject<void>();

  readonly kind = input<DocumentKind>('invoices');

  protected readonly search = signal('');
  protected readonly selectedTab = signal<string | null>(null);
  protected readonly tabs = computed(() => TABS[this.kind()]);
  protected readonly activeTab = computed(() => this.selectedTab() ?? this.tabs()[0].key);
  protected readonly isInvoices = computed(() => this.kind() === 'invoices');
  protected readonly opening = signal<number | null>(null);

  private readonly query = toSignal(
    toObservable(this.search).pipe(
      debounceTime(250),
      map((value) => value.trim().toLowerCase()),
      distinctUntilChanged(),
    ),
    { initialValue: '' },
  );

  protected readonly documents = toSignal(
    toObservable(this.kind).pipe(
      switchMap((kind) =>
        this.reload$.pipe(
          startWith(null),
          switchMap(() =>
            (kind === 'invoices' ? this.api.invoices() : this.api.estimates()).pipe(
              map((data): Remote<BillingDocument[]> => ({ state: 'ready', data })),
              catchError(() => of<Remote<BillingDocument[]>>({ state: 'error' })),
            ),
          ),
          startWith<Remote<BillingDocument[]>>({ state: 'loading' }),
        ),
      ),
    ),
    { initialValue: { state: 'loading' } as Remote<BillingDocument[]> },
  );

  private readonly all = computed(() => {
    const state = this.documents();
    return state.state === 'ready' ? state.data : [];
  });

  protected readonly counts = computed(() => {
    const counts: Record<string, number> = {};
    for (const tab of this.tabs()) {
      counts[tab.key] = this.all().filter((document) => this.inTab(document, tab)).length;
    }
    return counts;
  });

  protected readonly totals = computed(() => {
    const rows = this.rows();
    return {
      total: rows.reduce((sum, row) => sum + row.document.total, 0),
      due: rows.reduce((sum, row) => sum + row.document.amountDue, 0),
      currency: rows[0]?.document.currency ?? 'AZN',
    };
  });

  protected readonly rows = computed(() => {
    const tab = this.tabs().find((candidate) => candidate.key === this.activeTab()) ?? this.tabs()[0];
    const query = this.query();
    return this.all()
      .filter((document) => this.inTab(document, tab))
      .filter(
        (document) =>
          !query ||
          [document.number, document.client.name, document.car.plateNumber, `#${document.visitId}`]
            .filter(Boolean)
            .some((value) => value.toLowerCase().includes(query)),
      )
      .sort((a, b) => Date.parse(b.issuedAt) - Date.parse(a.issuedAt))
      .map((document) => ({
        document,
        avatar: initials(document.client.name),
        color: avatarColor(document.client.name),
        badge: statusView(document.status),
        payable: this.isInvoices() ? document.amountDue > 0 : prepaymentLeft(document) > 0,
        bonus: this.isInvoices() && canChangeBonus(document),
      }));
  });

  protected pay(document: BillingDocument): void {
    const prepayment = !this.isInvoices();
    this.dialog
      .open<PaymentDialog, PaymentDialogData, BillingDocument>(PaymentDialog, {
        data: { document, prepayment, maxAmount: prepayment ? prepaymentLeft(document) : document.amountDue },
        width: '480px',
        maxWidth: 'calc(100vw - 32px)',
      })
      .afterClosed()
      .pipe(filter((updated): updated is BillingDocument => updated !== undefined))
      .subscribe((updated) => {
        this.notifier.success(`${updated.number}: ${statusView(updated.status).label}`);
        this.reload$.next();
      });
  }

  protected bonuses(document: BillingDocument): void {
    this.dialog
      .open<BonusDialog, BonusDialogData, BillingDocument>(BonusDialog, {
        data: { document },
        width: '560px',
        maxWidth: 'calc(100vw - 32px)',
      })
      .afterClosed()
      .pipe(filter((updated): updated is BillingDocument => updated !== undefined))
      .subscribe((updated) => {
        this.notifier.success(
          updated.bonusPointsSpent > 0
            ? `${updated.number}: -${updated.discountPercent}% for ${updated.bonusPointsSpent} bonuses`
            : `${updated.number}: bonus discount removed`,
        );
        this.reload$.next();
      });
  }

  protected openPdf(document: BillingDocument): void {
    const target = window.open('', '_blank');
    this.opening.set(document.id);
    this.api
      .pdf(this.kind(), document.visitId)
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
    this.reload$.next();
  }

  private inTab(document: BillingDocument, tab: DocumentTab): boolean {
    return tab.statuses === null || tab.statuses.includes(document.status);
  }
}
