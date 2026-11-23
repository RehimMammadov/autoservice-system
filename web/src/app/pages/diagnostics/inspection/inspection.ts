import { DatePipe } from '@angular/common';
import { HttpClient, HttpContext } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { RouterLink } from '@angular/router';
import {
  Observable,
  Subject,
  catchError,
  combineLatest,
  debounceTime,
  filter,
  finalize,
  map,
  of,
  skip,
  startWith,
  switchMap,
} from 'rxjs';
import { DiagnosticsApi } from '../../../core/api/diagnostics.api';
import { CatalogPart, Fault, Inspection, PartRequest, RepairStage } from '../../../core/api/models';
import { PartsApi } from '../../../core/api/parts.api';
import { Remote } from '../../../core/api/remote';
import { AuthService } from '../../../core/auth/auth.service';
import { SKIP_ERROR_NOTIFICATION } from '../../../core/http/http-context';
import { LiveBoardService } from '../../../core/live/live-board.service';
import { ConfirmResult, confirmAction } from '../../../core/ui/confirm-dialog';
import { humanize, priorityView, statusView } from '../../../core/ui/labels';
import { PART_REQUEST_VIEW, notInFaults } from '../../../core/ui/part-request-status';
import { Notifier } from '../../../core/ui/notifier';
import { ApprovalPanel, EstimateSummary } from './approval-panel';
import { FaultForm } from './fault-form';
import { PartRequestsPanel } from './part-requests-panel';

const REPAIR_READY = new Set(['NOT_REQUIRED', 'RESERVED']);

@Component({
  selector: 'app-inspection',
  imports: [
    DatePipe,
    RouterLink,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
    MatTooltipModule,
    ApprovalPanel,
    FaultForm,
    PartRequestsPanel,
  ],
  templateUrl: './inspection.html',
  styleUrl: './inspection.scss',
})
export class InspectionPage {
  private readonly api = inject(DiagnosticsApi);
  private readonly partsApi = inject(PartsApi);
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  private readonly reload$ = new Subject<void>();

  readonly id = input<string>();
  readonly visitId = input<string>();

  protected readonly humanize = humanize;
  protected readonly priority = priorityView;
  protected readonly status = statusView;
  protected readonly busy = signal(false);
  protected readonly isAdmin = computed(() => this.auth.hasAnyRole(['ADMIN']));
  protected readonly canWork = computed(() => this.auth.hasAnyRole(['ADMIN', 'MECHANIC']));

  protected readonly inspection = toSignal(
    combineLatest([toObservable(this.id), toObservable(this.visitId)]).pipe(
      switchMap(([id, visitId]) =>
        this.reload$.pipe(
          startWith(null),
          switchMap(() =>
            this.load(id, visitId).pipe(
              map((data): Remote<Inspection> => ({ state: 'ready', data })),
              catchError(() => of<Remote<Inspection>>({ state: 'error' })),
            ),
          ),
          startWith<Remote<Inspection>>({ state: 'loading' }),
        ),
      ),
    ),
    { initialValue: { state: 'loading' } as Remote<Inspection> },
  );

  protected readonly current = computed(() => {
    const state = this.inspection();
    return state.state === 'ready' ? state.data : null;
  });

  protected readonly catalog = toSignal(
    this.api.catalog().pipe(catchError(() => of<CatalogPart[]>([]))),
    { initialValue: [] as CatalogPart[] },
  );

  protected readonly estimate = toSignal(
    toObservable(this.current).pipe(
      map((inspection) => (inspection?.status === 'COMPLETED' && this.isAdmin() ? inspection.visitId : null)),
      switchMap((visitId) =>
        visitId === null
          ? of(null)
          : this.http
              .get<EstimateSummary>(`/api/billing/estimates/${visitId}`, {
                context: new HttpContext().set(SKIP_ERROR_NOTIFICATION, true),
              })
              .pipe(catchError(() => of(null))),
      ),
    ),
    { initialValue: null },
  );

  protected readonly faults = computed(() =>
    (this.current()?.faults ?? []).map((fault) => ({
      fault,
      priority: priorityView(fault.priority),
      approval: statusView(fault.approval),
    })),
  );

  protected readonly hasStageActions = computed(() => {
    const status = this.current()?.status;
    return status === 'IN_PROGRESS' || status === 'COMPLETED' || status === 'APPROVED' || status === 'IN_REPAIR';
  });

  protected readonly canStartRepair = computed(() => {
    const inspection = this.current();
    return (
      inspection?.status === 'APPROVED' &&
      inspection.partsStatus !== null &&
      REPAIR_READY.has(inspection.partsStatus)
    );
  });

  constructor() {
    inject(LiveBoardService)
      .counter$.pipe(skip(1), debounceTime(500), takeUntilDestroyed())
      .subscribe(() => this.reload$.next());
  }

  protected faultAdded(fault: Fault): void {
    const warranty = fault.warrantyVisitId ? ` (warranty, visit #${fault.warrantyVisitId})` : '';
    this.notifier.success(`Fault "${fault.title}" added, ${fault.mechanicName} assigned${warranty}`);
    this.reload$.next();
  }

  protected partAdded(): void {
    this.reload$.next();
  }

  protected decided(inspection: Inspection): void {
    const decided = inspection.faults.filter((fault) => !fault.ordered);
    const approved = decided.filter((fault) => fault.approval === 'APPROVED').length;
    this.notifier.success(`Client decision saved: ${approved} of ${decided.length} approved`);
    this.reload$.next();
  }

  protected removeFault(inspection: Inspection, fault: Fault): void {
    this.confirm(
      `Remove "${fault.title}"?`,
      'The fault and its parts are removed from this inspection.',
      'Remove',
      true,
    )
      .pipe(switchMap(() => this.run(this.api.removeFault(inspection.id, fault.id))))
      .subscribe(() => this.done('Fault removed'));
  }

  protected complete(inspection: Inspection): void {
    this.partsApi
      .partRequests(null, inspection.visitId)
      .pipe(
        catchError(() => of([] as PartRequest[])),
        map((requests) => notInFaults(requests, inspection.faults)),
        switchMap((leftOut) =>
          leftOut.length === 0
            ? this.confirm('Complete the inspection?', this.completeMessage(inspection), 'Complete inspection')
            : this.confirm(
                `${leftOut.length} part request(s) not added to any fault`,
                this.leftOutMessage(leftOut),
                'Complete and close requests',
                true,
              ),
        ),
        switchMap(() => this.run(this.api.complete(inspection.id))),
      )
      .subscribe(() => this.done('Inspection completed, estimate sent to the client'));
  }

  private leftOutMessage(requests: PartRequest[]): string {
    const lines = requests.map(
      (request) =>
        `• #${request.id} ${request.partName} × ${request.quantity} (${PART_REQUEST_VIEW[request.status].label.toLowerCase()})`,
    );
    return [
      ...lines,
      '',
      'Need the part? Go back and use "Add to fault" in Part requests.',
      'Completing now closes these requests as "Inspection completed without this part" and asks the warehouse to cancel open supplier orders.',
    ].join('\n');
  }

  private completeMessage(inspection: Inspection): string {
    const total = `${inspection.faultCount} item(s), ${inspection.totalLaborHours} h of labor. Parts are put on hold and the estimate is sent to billing.`;
    return inspection.faults.every((fault) => fault.ordered)
      ? `${total} Only works ordered by the client: the estimate is approved automatically.`
      : total;
  }

  protected repair(inspection: Inspection, stage: RepairStage): void {
    const starting = stage === 'IN_REPAIR';
    this.confirm(
      starting ? 'Start the repair?' : 'Complete the repair?',
      starting
        ? `${inspection.plateNumber} goes into repair. The client sees the estimated completion time.`
        : 'Used parts are written off, the final invoice is issued and the car becomes ready to release.',
      starting ? 'Start repair' : 'Complete repair',
    )
      .pipe(switchMap(() => this.run(this.api.changeRepairStatus(inspection.visitId, stage))))
      .subscribe(() => this.done(starting ? 'Repair started' : 'Repair completed, car is ready'));
  }

  private load(id: string | undefined, visitId: string | undefined): Observable<Inspection> {
    if (id) {
      return this.api.inspection(Number(id));
    }
    return this.api.inspectionOfVisit(Number(visitId));
  }

  private confirm(title: string, message: string, confirmLabel: string, danger = false) {
    return confirmAction(this.dialog, { title, message, confirmLabel, danger }).pipe(
      filter((result): result is ConfirmResult => result !== undefined),
    );
  }

  private run<T>(action: Observable<T>): Observable<T> {
    this.busy.set(true);
    return action.pipe(finalize(() => this.busy.set(false)));
  }

  private done(message: string): void {
    this.notifier.success(message);
    this.reload$.next();
  }
}
