import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatIconModule } from '@angular/material/icon';
import { finalize } from 'rxjs';
import { DiagnosticsApi } from '../../../core/api/diagnostics.api';
import { Inspection } from '../../../core/api/models';
import { errorMessage } from '../../../core/http/problem';
import { priorityView } from '../../../core/ui/labels';

export interface EstimateSummary {
  number: string;
  subtotal: number;
  discountPercent: number | null;
  discountAmount: number | null;
  total: number;
  prepaymentRequired: number | null;
  currency: string;
}

type Decision = 'approve' | 'reject';

@Component({
  selector: 'app-approval-panel',
  imports: [DecimalPipe, MatButtonModule, MatButtonToggleModule, MatIconModule],
  template: `
    @if (estimate(); as current) {
      <div class="estimate">
        <span>Estimate <strong>{{ current.number }}</strong></span>
        <span>Subtotal {{ current.subtotal | number: '1.2-2' }} {{ current.currency }}</span>
        @if (current.discountAmount) {
          <span class="badge badge-success">-{{ current.discountPercent }}% loyalty</span>
        }
        <span class="total">Total {{ current.total | number: '1.2-2' }} {{ current.currency }}</span>
        @if (current.prepaymentRequired) {
          <span class="badge badge-warning">
            Prepayment {{ current.prepaymentRequired | number: '1.2-2' }} {{ current.currency }}
          </span>
        }
      </div>
    }

    @if (ordered().length) {
      <p class="ordered">
        <span class="badge badge-primary">Ordered by client</span>
        {{ orderedTitles() }} · already approved at reception
      </p>
    }

    <ul class="decisions">
      @for (fault of pending(); track fault.id) {
        <li>
          <span [class]="'badge badge-' + priority(fault.priority).tone">{{ priority(fault.priority).label }}</span>
          <span class="row-text">
            <strong>{{ fault.title }}</strong>
            <small>
              {{ fault.laborHours }} h
              @if (fault.parts.length) {
                · {{ fault.parts.length }} part(s)
              }
            </small>
          </span>
          <mat-button-toggle-group
            [value]="decisions()[fault.id]"
            (change)="decide(fault.id, $event.value)"
            [attr.aria-label]="'Decision for ' + fault.title"
            hideSingleSelectionIndicator
          >
            <mat-button-toggle value="approve" class="approve">Approve</mat-button-toggle>
            <mat-button-toggle value="reject" class="reject">Reject</mat-button-toggle>
          </mat-button-toggle-group>
        </li>
      }
    </ul>

    @if (error(); as message) {
      <p class="error" role="alert">{{ message }}</p>
    }

    <div class="footer">
      <span class="muted">
        Approved: {{ approvedCount() }} of {{ pending().length }} · {{ approvedHours() }} h of labor.
        Rejected parts go back to stock.
      </span>
      <div class="form-actions">
        <button mat-stroked-button type="button" (click)="setAll('reject')">Reject all</button>
        <button mat-stroked-button type="button" (click)="setAll('approve')">Approve all</button>
        <button mat-flat-button type="button" [disabled]="!complete() || saving()" (click)="submit()">
          <mat-icon>check</mat-icon>
          Save client decision
        </button>
      </div>
    </div>
  `,
  styles: `
    .estimate {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 8px 20px;
      margin-bottom: 16px;
      padding: 12px 16px;
      border-radius: var(--app-radius-sm);
      background: var(--app-surface-muted);
    }

    .total {
      font-weight: 600;
    }

    .ordered {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 8px;
      margin: 0 0 8px;
    }

    .decisions {
      list-style: none;
      margin: 0;
      padding: 0;

      li {
        display: flex;
        align-items: center;
        gap: 12px;
        padding: 12px 0;
        border-bottom: 1px solid var(--app-border);
      }
    }

    mat-button-toggle-group {
      flex: none;
    }

    .approve.mat-button-toggle-checked {
      background: var(--app-success-soft);
      color: var(--app-success);
    }

    .reject.mat-button-toggle-checked {
      background: var(--app-danger-soft);
      color: var(--app-danger);
    }

    .footer {
      display: flex;
      align-items: center;
      justify-content: space-between;
      flex-wrap: wrap;
      gap: 12px;
      margin-top: 16px;
    }

    .error {
      margin: 12px 0 0;
      color: var(--app-danger);
    }

    @media (max-width: 600px) {
      .decisions li {
        flex-wrap: wrap;
      }
    }
  `,
})
export class ApprovalPanel {
  private readonly api = inject(DiagnosticsApi);

  readonly inspection = input.required<Inspection>();
  readonly estimate = input<EstimateSummary | null>(null);
  readonly decided = output<Inspection>();

  protected readonly priority = priorityView;
  protected readonly decisions = signal<Record<number, Decision | undefined>>({});
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly pending = computed(() => this.inspection().faults.filter((fault) => !fault.ordered));
  protected readonly ordered = computed(() => this.inspection().faults.filter((fault) => fault.ordered));
  protected readonly orderedTitles = computed(() =>
    this.ordered()
      .map((fault) => fault.title)
      .join(', '),
  );

  protected readonly complete = computed(() =>
    this.pending().every((fault) => this.decisions()[fault.id] !== undefined),
  );
  protected readonly approvedCount = computed(
    () => this.pending().filter((fault) => this.decisions()[fault.id] === 'approve').length,
  );
  protected readonly approvedHours = computed(() =>
    this.pending()
      .filter((fault) => this.decisions()[fault.id] === 'approve')
      .reduce((sum, fault) => sum + Number(fault.laborHours), 0),
  );

  constructor() {
    effect(() => {
      this.inspection();
      this.decisions.set({});
    });
  }

  protected decide(faultId: number, decision: Decision): void {
    this.decisions.update((current) => ({ ...current, [faultId]: decision }));
  }

  protected setAll(decision: Decision): void {
    this.decisions.set(
      Object.fromEntries(this.pending().map((fault) => [fault.id, decision])),
    );
  }

  protected submit(): void {
    const inspection = this.inspection();
    this.saving.set(true);
    this.error.set(null);
    this.api
      .approve(
        inspection.visitId,
        this.pending().map((fault) => ({
          faultId: fault.id,
          approved: this.decisions()[fault.id] === 'approve',
        })),
      )
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (updated) => this.decided.emit(updated),
        error: (error: HttpErrorResponse) => this.error.set(errorMessage(error)),
      });
  }
}
