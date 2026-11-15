import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatPaginatorModule } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Observable, Subject, debounceTime, distinctUntilChanged, filter, finalize, map, switchMap } from 'rxjs';
import { PartRequestCounter } from '../../../core/api/part-request-counter';
import { PartRequest, PartRequestStatus, SupplierOrder } from '../../../core/api/models';
import { PartsApi } from '../../../core/api/parts.api';
import { remote } from '../../../core/api/remote';
import { errorMessage } from '../../../core/http/problem';
import { ConfirmResult, confirmAction } from '../../../core/ui/confirm-dialog';
import { PART_REQUEST_VIEW, canIssue, canOrder, canReject } from '../../../core/ui/part-request-status';
import { Notifier } from '../../../core/ui/notifier';
import { NewOrderDialog, NewOrderDialogData } from '../new-order-dialog';
import { RejectRequestDialog } from './reject-request-dialog';

export const REQUESTS_PAGE_SIZE = 20;

interface RequestTab {
  key: string;
  label: string;
  statuses: PartRequestStatus[] | null;
}

const TABS: RequestTab[] = [
  { key: 'open', label: 'To handle', statuses: ['NEW', 'RECEIVED'] },
  { key: 'ordered', label: 'Ordered', statuses: ['ORDERED'] },
  { key: 'done', label: 'Done', statuses: ['ISSUED', 'USED'] },
  { key: 'rejected', label: 'Rejected', statuses: ['REJECTED'] },
  { key: 'all', label: 'All', statuses: null },
];

export function matchesRequest(request: PartRequest, query: string): boolean {
  if (!query) {
    return true;
  }
  const compact = query.replace(/[\s-]/g, '');
  return (
    request.partName.toLowerCase().includes(query) ||
    (request.partNumber ?? '').toLowerCase().includes(query) ||
    (request.plateNumber ?? '').toLowerCase().replace(/[\s-]/g, '').includes(compact) ||
    request.requestedBy.toLowerCase().includes(query) ||
    `#${request.id}` === query ||
    `#${request.visitId}` === query ||
    String(request.visitId) === query
  );
}

@Component({
  selector: 'app-part-requests',
  imports: [
    DatePipe,
    MatButtonModule,
    MatIconModule,
    MatMenuModule,
    MatPaginatorModule,
    MatProgressSpinnerModule,
    MatTooltipModule,
  ],
  templateUrl: './requests.html',
  styleUrl: './requests.scss',
})
export class PartRequestsPage {
  private readonly api = inject(PartsApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  private readonly counter = inject(PartRequestCounter);
  private readonly reload$ = new Subject<void>();

  protected readonly tabs = TABS;
  protected readonly pageSize = REQUESTS_PAGE_SIZE;
  protected readonly activeTab = signal('open');
  protected readonly search = signal('');
  protected readonly pageIndex = signal(0);
  protected readonly busy = signal<number | null>(null);
  protected readonly canIssue = canIssue;
  protected readonly canOrder = canOrder;
  protected readonly canReject = canReject;

  private readonly query = toSignal(
    toObservable(this.search).pipe(
      debounceTime(250),
      map((value) => value.trim().toLowerCase()),
      distinctUntilChanged(),
    ),
    { initialValue: '' },
  );

  protected readonly requests = remote(() => this.api.partRequests(), this.reload$);

  private readonly all = computed(() => {
    const state = this.requests();
    return state.state === 'ready' ? state.data : [];
  });

  protected readonly counts = computed(() => {
    const counts: Record<string, number> = {};
    for (const tab of TABS) {
      counts[tab.key] = this.all().filter((request) => this.inTab(request, tab)).length;
    }
    return counts;
  });

  private readonly filtered = computed(() => {
    const tab = TABS.find((candidate) => candidate.key === this.activeTab()) ?? TABS[0];
    const query = this.query();
    return this.all().filter((request) => this.inTab(request, tab) && matchesRequest(request, query));
  });

  protected readonly total = computed(() => this.filtered().length);

  protected readonly rows = computed(() => {
    const start = this.pageIndex() * REQUESTS_PAGE_SIZE;
    return this.filtered()
      .slice(start, start + REQUESTS_PAGE_SIZE)
      .map((request) => ({ request, badge: PART_REQUEST_VIEW[request.status] }));
  });

  constructor() {
    effect(() => {
      this.query();
      this.activeTab();
      this.pageIndex.set(0);
    });
  }

  protected order(request: PartRequest): void {
    this.dialog
      .open<NewOrderDialog, NewOrderDialogData, SupplierOrder>(NewOrderDialog, {
        data: { partId: request.partId, name: request.partName, quantity: request.quantity },
        width: '640px',
        maxWidth: 'calc(100vw - 32px)',
      })
      .afterClosed()
      .pipe(
        filter((order): order is SupplierOrder => order !== undefined),
        switchMap((order) => this.run(request, this.api.linkPartRequestOrder(request.id, order.id))),
      )
      .subscribe({
        next: (updated) => this.done(`Request #${updated.id} ordered with supplier order #${updated.supplierOrderId}`),
        error: (error: HttpErrorResponse) => this.notifier.error(errorMessage(error)),
      });
  }

  protected receive(request: PartRequest): void {
    this.confirm(
      `Mark request #${request.id} as received?`,
      'Usually it happens automatically when the supplier order is delivered.',
      'Received',
    )
      .pipe(switchMap(() => this.run(request, this.api.receivePartRequest(request.id))))
      .subscribe({
        next: (updated) => this.done(`Request #${updated.id} received`),
        error: (error: HttpErrorResponse) => this.notifier.error(errorMessage(error)),
      });
  }

  protected issue(request: PartRequest): void {
    this.confirm(
      `Issue ${request.partName} × ${request.quantity}?`,
      `The part is handed over to ${request.requestedBy} for visit #${request.visitId}. The mechanic adds it to the fault, that reserves it in stock.`,
      'Issue',
    )
      .pipe(switchMap(() => this.run(request, this.api.issuePartRequest(request.id))))
      .subscribe({
        next: (updated) => this.done(`Request #${updated.id} issued to ${updated.requestedBy}`),
        error: (error: HttpErrorResponse) => this.notifier.error(errorMessage(error)),
      });
  }

  protected reject(request: PartRequest): void {
    this.dialog
      .open<RejectRequestDialog, PartRequest, string>(RejectRequestDialog, {
        data: request,
        width: '480px',
        maxWidth: 'calc(100vw - 32px)',
      })
      .afterClosed()
      .pipe(
        filter((reason): reason is string => !!reason),
        switchMap((reason) => this.run(request, this.api.rejectPartRequest(request.id, reason))),
      )
      .subscribe({
        next: (updated) => this.done(`Request #${updated.id} rejected`),
        error: (error: HttpErrorResponse) => this.notifier.error(errorMessage(error)),
      });
  }

  protected reload(): void {
    this.reload$.next();
  }

  private run(request: PartRequest, action: Observable<PartRequest>): Observable<PartRequest> {
    this.busy.set(request.id);
    return action.pipe(finalize(() => this.busy.set(null)));
  }

  private done(message: string): void {
    this.notifier.success(message);
    this.reload$.next();
    this.counter.refresh();
  }

  private confirm(title: string, message: string, confirmLabel: string) {
    return confirmAction(this.dialog, { title, message, confirmLabel }).pipe(
      filter((result): result is ConfirmResult => result !== undefined),
    );
  }

  private inTab(request: PartRequest, tab: RequestTab): boolean {
    return tab.statuses === null || tab.statuses.includes(request.status);
  }
}
