import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, output, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Subject, catchError, filter, finalize, merge, of, startWith, switchMap, timer } from 'rxjs';
import { CatalogPart, Fault, InspectionStatus, PartRequest } from '../../../core/api/models';
import { PartsApi } from '../../../core/api/parts.api';
import { AuthService } from '../../../core/auth/auth.service';
import { errorMessage } from '../../../core/http/problem';
import { ConfirmResult, confirmAction } from '../../../core/ui/confirm-dialog';
import { PART_REQUEST_VIEW, canAddToFault, canRemove } from '../../../core/ui/part-request-status';
import { Notifier } from '../../../core/ui/notifier';
import { AddToFaultDialog, AddToFaultDialogData } from './add-to-fault-dialog';
import { RequestPartDialog, RequestPartDialogData } from './request-part-dialog';

export const PANEL_REFRESH_MS = 20000;

@Component({
  selector: 'app-part-requests-panel',
  imports: [DatePipe, MatButtonModule, MatIconModule, MatTooltipModule],
  template: `
    <section class="card">
      <div class="card-header">
        <div>
          <h2 class="card-title"><mat-icon>move_to_inbox</mat-icon>Part requests</h2>
          <p class="card-description">
            A part is missing or not in the catalog? Ask the warehouse. As soon as it is in the catalog, add it to
            the fault: it is reserved for this repair and the request closes by itself.
          </p>
        </div>
        @if (canRequest()) {
          <button mat-stroked-button type="button" (click)="request()">
            <mat-icon>add</mat-icon>
            Request part
          </button>
        }
      </div>
      @if (rows().length > 0) {
        <ul class="requests">
          @for (row of rows(); track row.request.id) {
            <li>
              <span class="row-text">
                <strong>{{ row.request.partName }} × {{ row.request.quantity }}</strong>
                <small>
                  #{{ row.request.id }} · {{ row.request.requestedBy }} ·
                  {{ row.request.createdAt | date: 'dd.MM.yyyy HH:mm' }}
                  @if (row.request.partNumber) {
                    · {{ row.request.partNumber }}
                  }
                  @if (row.request.status === 'ORDERED' && row.request.expectedAt) {
                    · expected {{ row.request.expectedAt | date: 'dd.MM.yyyy' }}
                  }
                  @if (row.request.rejectReason) {
                    · {{ row.request.rejectReason }}
                  }
                </small>
              </span>
              @if (row.inFault; as title) {
                <span class="in-fault" [matTooltip]="'Added to the fault: ' + title">
                  <mat-icon>link</mat-icon>
                  {{ title }}
                </span>
              } @else if (row.canAdd) {
                <button mat-stroked-button type="button" class="add" (click)="addToFault(row.request)">
                  <mat-icon>playlist_add</mat-icon>
                  Add to fault
                </button>
              }
              <span [class]="'badge badge-' + row.badge.tone">{{ row.badge.label }}</span>
              @if (row.canRemove) {
                <button
                  mat-icon-button
                  type="button"
                  class="remove"
                  matTooltip="Remove the request, it is not ordered yet"
                  [attr.aria-label]="'Remove request #' + row.request.id"
                  [disabled]="removing() === row.request.id"
                  (click)="remove(row.request)"
                >
                  <mat-icon>delete</mat-icon>
                </button>
              }
            </li>
          }
        </ul>
      } @else {
        <p class="muted empty">No part requests for this visit</p>
      }
    </section>
  `,
  styles: `
    .requests {
      display: flex;
      flex-direction: column;
      gap: 10px;
      margin: 0;
      padding: 0;
      list-style: none;

      li {
        display: flex;
        align-items: center;
        gap: 12px;
        padding: 10px 12px;
        border: 1px solid var(--app-border);
        border-radius: var(--app-radius-sm);
      }
    }

    .empty {
      margin: 0;
    }

    .add,
    .remove {
      flex: none;
    }

    .in-fault {
      display: inline-flex;
      align-items: center;
      gap: 4px;
      max-width: 220px;
      overflow: hidden;
      color: var(--app-success);
      font-size: 12px;
      white-space: nowrap;
      text-overflow: ellipsis;

      mat-icon {
        flex: none;
        width: 16px;
        height: 16px;
        font-size: 16px;
      }
    }
  `,
})
export class PartRequestsPanel {
  private readonly api = inject(PartsApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  private readonly auth = inject(AuthService);
  private readonly reload$ = new Subject<void>();

  protected readonly removing = signal<number | null>(null);

  readonly visitId = input.required<number>();
  readonly plateNumber = input.required<string>();
  readonly catalog = input<CatalogPart[]>([]);
  readonly canRequest = input(false);
  readonly inspectionId = input<number | null>(null);
  readonly inspectionStatus = input<InspectionStatus | null>(null);
  readonly faults = input<Fault[]>([]);
  readonly partAdded = output<Fault>();

  private readonly requests = toSignal(
    toObservable(this.visitId).pipe(
      switchMap((visitId) =>
        merge(this.reload$, timer(0, PANEL_REFRESH_MS)).pipe(
          switchMap(() => this.api.partRequests(null, visitId).pipe(catchError(() => of(null)))),
          filter((requests): requests is PartRequest[] => requests !== null),
          startWith([] as PartRequest[]),
        ),
      ),
    ),
    { initialValue: [] as PartRequest[] },
  );

  protected readonly rows = computed(() => {
    const editable = this.inspectionStatus() === 'IN_PROGRESS' && this.faults().length > 0;
    return this.requests().map((request) => {
      const inFault =
        this.faults().find((fault) => fault.parts.some((part) => part.partNumber === request.partNumber))?.title ?? null;
      return {
        request,
        badge: PART_REQUEST_VIEW[request.status],
        inFault: request.partNumber ? inFault : null,
        canAdd: editable && canAddToFault(request),
        canRemove: this.canRequest() && canRemove(request, this.auth.user()),
      };
    });
  });

  protected remove(request: PartRequest): void {
    confirmAction(this.dialog, {
      title: `Remove request #${request.id}?`,
      message: `${request.partName} × ${request.quantity} is not ordered yet. The request is deleted and the warehouse is notified.`,
      confirmLabel: 'Remove',
      danger: true,
    })
      .pipe(
        filter((result): result is ConfirmResult => result !== undefined),
        switchMap(() => {
          this.removing.set(request.id);
          return this.api.removePartRequest(request.id).pipe(finalize(() => this.removing.set(null)));
        }),
      )
      .subscribe({
        next: () => {
          this.notifier.success(`Request #${request.id} removed: ${request.partName}`);
          this.reload$.next();
        },
        error: (error: HttpErrorResponse) => {
          this.notifier.error(errorMessage(error));
          this.reload$.next();
        },
      });
  }

  protected addToFault(request: PartRequest): void {
    const inspectionId = this.inspectionId();
    if (inspectionId === null) {
      return;
    }
    this.dialog
      .open<AddToFaultDialog, AddToFaultDialogData, Fault>(AddToFaultDialog, {
        data: { inspectionId, request, faults: this.faults() },
        width: '480px',
        maxWidth: 'calc(100vw - 32px)',
      })
      .afterClosed()
      .pipe(filter((fault): fault is Fault => fault !== undefined))
      .subscribe((fault) => {
        this.notifier.success(`${request.partName} added to "${fault.title}"`);
        this.partAdded.emit(fault);
        this.reload$.next();
      });
  }

  protected request(): void {
    this.dialog
      .open<RequestPartDialog, RequestPartDialogData, PartRequest>(RequestPartDialog, {
        data: { visitId: this.visitId(), plateNumber: this.plateNumber(), catalog: this.catalog() },
        width: '560px',
        maxWidth: 'calc(100vw - 32px)',
      })
      .afterClosed()
      .pipe(filter((created): created is PartRequest => created !== undefined))
      .subscribe((created) => {
        this.notifier.success(`Request #${created.id} sent to the warehouse: ${created.partName} × ${created.quantity}`);
        this.reload$.next();
      });
  }
}
