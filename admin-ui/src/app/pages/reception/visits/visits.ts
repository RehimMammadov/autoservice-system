import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router, RouterLink } from '@angular/router';
import { Subject, debounceTime, distinctUntilChanged, filter, map, skip, switchMap } from 'rxjs';
import { VisitDetails, VisitStatus } from '../../../core/api/models';
import { ReceptionApi } from '../../../core/api/reception.api';
import { remote } from '../../../core/api/remote';
import { AuthService } from '../../../core/auth/auth.service';
import { LiveBoardService } from '../../../core/live/live-board.service';
import { ConfirmResult, confirmAction } from '../../../core/ui/confirm-dialog';
import { avatarColor, initials, statusView } from '../../../core/ui/labels';
import { Notifier } from '../../../core/ui/notifier';

interface VisitTab {
  key: string;
  label: string;
  statuses: VisitStatus[] | null;
}

const CANCELLABLE: VisitStatus[] = ['WAITING_BAY', 'WAITING_INSPECTION'];
const RELEASABLE: VisitStatus[] = ['READY', 'REJECTED_BY_CLIENT'];

export const VISIT_TABS: VisitTab[] = [
  {
    key: 'active',
    label: 'Active',
    statuses: [
      'WAITING_BAY',
      'WAITING_INSPECTION',
      'INSPECTED',
      'WAITING_APPROVAL',
      'WAITING_PARTS',
      'IN_REPAIR',
      'READY',
      'REJECTED_BY_CLIENT',
    ],
  },
  { key: 'waiting', label: 'Waiting', statuses: ['WAITING_BAY', 'WAITING_INSPECTION'] },
  { key: 'diagnosis', label: 'Diagnosis', statuses: ['INSPECTED', 'WAITING_APPROVAL'] },
  { key: 'parts', label: 'Waiting parts', statuses: ['WAITING_PARTS'] },
  { key: 'repair', label: 'In repair', statuses: ['IN_REPAIR'] },
  { key: 'ready', label: 'Ready to release', statuses: ['READY', 'REJECTED_BY_CLIENT'] },
  { key: 'closed', label: 'Closed', statuses: ['RELEASED', 'CANCELLED'] },
  { key: 'all', label: 'All', statuses: null },
];

@Component({
  selector: 'app-visits',
  imports: [
    DatePipe,
    DecimalPipe,
    RouterLink,
    MatButtonModule,
    MatIconModule,
    MatMenuModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './visits.html',
})
export class VisitsPage {
  private readonly api = inject(ReceptionApi);
  private readonly auth = inject(AuthService);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  private readonly router = inject(Router);
  private readonly reload$ = new Subject<void>();

  protected readonly tabs = VISIT_TABS;
  protected readonly activeTab = signal('active');
  protected readonly search = signal('');
  protected readonly busyVisit = signal<number | null>(null);
  protected readonly canRegister = computed(() => this.auth.hasAnyRole(['ADMIN']));
  protected readonly canCancel = computed(() => this.auth.hasAnyRole(['ADMIN']));
  protected readonly canRelease = computed(() => this.auth.hasAnyRole(['ADMIN', 'CASHIER']));
  protected readonly canOpenInspection = computed(() => this.auth.hasAnyRole(['ADMIN', 'MECHANIC']));

  private readonly query = toSignal(
    toObservable(this.search).pipe(
      debounceTime(250),
      map((value) => value.trim().toLowerCase()),
      distinctUntilChanged(),
    ),
    { initialValue: '' },
  );

  protected readonly visits = remote(() => this.api.visits(), this.reload$);

  private readonly all = computed(() => {
    const state = this.visits();
    return state.state === 'ready' ? state.data : [];
  });

  protected readonly counts = computed(() => {
    const counts: Record<string, number> = {};
    for (const tab of VISIT_TABS) {
      counts[tab.key] = this.all().filter((visit) => this.inTab(visit, tab)).length;
    }
    return counts;
  });

  protected readonly rows = computed(() => {
    const tab = VISIT_TABS.find((candidate) => candidate.key === this.activeTab()) ?? VISIT_TABS[0];
    const query = this.query();
    return this.all()
      .filter((visit) => this.inTab(visit, tab))
      .filter((visit) => !query || this.matches(visit, query))
      .sort((a, b) => Date.parse(b.arrivedAt) - Date.parse(a.arrivedAt))
      .map((visit) => ({
        visit,
        avatar: initials(visit.clientName),
        color: avatarColor(visit.clientName),
        badge: statusView(visit.status),
        cancellable: CANCELLABLE.includes(visit.status),
        releasable: RELEASABLE.includes(visit.status) && visit.paid,
        awaitingPayment: RELEASABLE.includes(visit.status) && !visit.paid,
      }));
  });

  constructor() {
    inject(LiveBoardService)
      .counter$.pipe(skip(1), debounceTime(500), takeUntilDestroyed())
      .subscribe(() => this.reload$.next());
  }

  protected openHistory(visit: VisitDetails): void {
    void this.router.navigate(['/reception/cars', visit.plateNumber]);
  }

  protected openNotifications(visit: VisitDetails): void {
    void this.router.navigate(['/reception/notifications'], { queryParams: { visit: visit.id } });
  }

  protected openInspection(visit: VisitDetails): void {
    void this.router.navigate(['/diagnostics/visits', visit.id]);
  }

  protected cancel(visit: VisitDetails): void {
    confirmAction(this.dialog, {
      title: `Cancel visit #${visit.id}?`,
      message: `${visit.brand} ${visit.model} (${visit.plateNumber}) leaves before the inspection. The bay or queue place is freed.`,
      confirmLabel: 'Cancel visit',
      reasonLabel: 'Reason',
      danger: true,
    })
      .pipe(
        filter((result): result is ConfirmResult => result !== undefined),
        switchMap((result) => {
          this.busyVisit.set(visit.id);
          return this.api.cancel(visit.id, result.reason);
        }),
      )
      .subscribe({
        next: () => this.done(`Visit #${visit.id} cancelled`),
        error: () => this.busyVisit.set(null),
      });
  }

  protected release(visit: VisitDetails): void {
    confirmAction(this.dialog, {
      title: `Release ${visit.plateNumber}?`,
      message: `The car is handed back to ${visit.clientName} and ${visit.bayName ?? 'its bay'} becomes free for the next car in the queue.`,
      confirmLabel: 'Release car',
    })
      .pipe(
        filter((result): result is ConfirmResult => result !== undefined),
        switchMap(() => {
          this.busyVisit.set(visit.id);
          return this.api.release(visit.id);
        }),
      )
      .subscribe({
        next: () => this.done(`${visit.plateNumber} released`),
        error: () => this.busyVisit.set(null),
      });
  }

  protected reload(): void {
    this.reload$.next();
  }

  private done(message: string): void {
    this.busyVisit.set(null);
    this.notifier.success(message);
    this.reload$.next();
  }

  private inTab(visit: VisitDetails, tab: VisitTab): boolean {
    return tab.statuses === null || tab.statuses.includes(visit.status);
  }

  private matches(visit: VisitDetails, query: string): boolean {
    return [visit.plateNumber, visit.clientName, visit.clientPhone, visit.brand, visit.model, `#${visit.id}`]
      .filter(Boolean)
      .some((value) => value.toLowerCase().includes(query));
  }
}
