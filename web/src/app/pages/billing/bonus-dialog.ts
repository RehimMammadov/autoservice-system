import { CurrencyPipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { catchError, finalize, map, of } from 'rxjs';
import { BillingApi } from '../../core/api/billing.api';
import { BillingDocument, BonusAccount } from '../../core/api/models';
import { Remote } from '../../core/api/remote';
import { errorMessage } from '../../core/http/problem';
import { bonusPreview } from './bonus';

export interface BonusDialogData {
  document: BillingDocument;
}

@Component({
  selector: 'app-bonus-dialog',
  imports: [
    CurrencyPipe,
    DecimalPipe,
    MatButtonModule,
    MatDialogModule,
    MatIconModule,
    MatProgressSpinnerModule,
  ],
  template: `
    <h2 mat-dialog-title>Bonuses · {{ document.number }}</h2>
    <mat-dialog-content>
      <dl class="facts">
        <div>
          <dt>Client</dt>
          <dd>{{ document.client.name }}</dd>
        </div>
        <div>
          <dt>Subtotal</dt>
          <dd>{{ document.subtotal | currency: currency : 'symbol-narrow' }}</dd>
        </div>
      </dl>
      @switch (account().state) {
        @case ('loading') {
          <div class="center"><mat-spinner diameter="28" /></div>
        }
        @case ('error') {
          <p class="error" role="alert">Bonus balance is not available, try again later.</p>
        }
        @default {
          <p class="balance">
            <mat-icon>redeem</mat-icon>
            Balance <strong>{{ balance() | number }} bonuses</strong>
          </p>
          @if (document.bonusPointsSpent > 0) {
            <div class="applied">
              <mat-icon>check_circle</mat-icon>
              <span>
                <strong>-{{ document.discountPercent }}%</strong> for
                {{ document.bonusPointsSpent | number }} bonuses:
                {{ document.discountAmount | currency: currency : 'symbol-narrow' }} off, total
                {{ document.total | currency: currency : 'symbol-narrow' }}
              </span>
            </div>
            <p class="muted hint">Removing the discount returns the bonuses to the client.</p>
          } @else {
            <div class="tiers" role="radiogroup" aria-label="Bonus discount">
              @for (tier of tiers(); track tier.points) {
                <button
                  type="button"
                  role="radio"
                  class="tier"
                  [class.selected]="selected() === tier.points"
                  [attr.aria-checked]="selected() === tier.points"
                  [disabled]="!tier.available"
                  (click)="selected.set(tier.points)"
                >
                  <span class="percent">-{{ tier.percent }}%</span>
                  <span class="cost">{{ tier.points | number }} bonuses</span>
                  @if (tier.available) {
                    <span class="preview">
                      -{{ tier.preview.discount | currency: currency : 'symbol-narrow' }} · pay
                      {{ tier.preview.due | currency: currency : 'symbol-narrow' }}
                    </span>
                  } @else {
                    <span class="preview muted">{{ tier.missing | number }} more needed</span>
                  }
                </button>
              }
            </div>
            <p class="muted hint">
              The discount applies to the whole invoice. The rest of the balance stays with the
              client.
            </p>
          }
        }
      }
      @if (error(); as message) {
        <p class="error" role="alert">{{ message }}</p>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" mat-dialog-close>Back</button>
      @if (document.bonusPointsSpent > 0) {
        <button
          mat-flat-button
          type="button"
          class="danger"
          [disabled]="saving()"
          (click)="remove()"
        >
          Remove discount
        </button>
      } @else {
        <button
          mat-flat-button
          type="button"
          [disabled]="saving() || selected() === null"
          (click)="apply()"
        >
          Apply discount
        </button>
      }
    </mat-dialog-actions>
  `,
  styles: `
    .facts {
      margin-bottom: 16px;
      grid-template-columns: repeat(2, minmax(0, 1fr));
    }

    .center {
      display: flex;
      justify-content: center;
      padding: 16px;
    }

    .balance,
    .applied {
      display: flex;
      align-items: center;
      gap: 8px;
      margin: 0 0 12px;
    }

    .balance mat-icon {
      color: var(--app-primary);
    }

    .applied {
      padding: 12px;
      border: 1px solid var(--app-border);
      border-radius: var(--app-radius-sm);

      mat-icon {
        flex: none;
        color: var(--app-success);
      }
    }

    .tiers {
      display: grid;
      grid-template-columns: repeat(3, minmax(0, 1fr));
      gap: 8px;
    }

    .tier {
      display: flex;
      flex-direction: column;
      gap: 4px;
      padding: 12px;
      border: 1px solid var(--app-border);
      border-radius: var(--app-radius-sm);
      background: transparent;
      color: inherit;
      font: inherit;
      text-align: left;
      cursor: pointer;

      &.selected {
        border-color: var(--app-primary);
        box-shadow: 0 0 0 1px var(--app-primary);
      }

      &:disabled {
        cursor: not-allowed;
        opacity: 0.55;
      }
    }

    .percent {
      font-size: 20px;
      font-weight: 600;
    }

    .cost,
    .preview {
      font-size: 12px;
    }

    .hint {
      margin: 12px 0 0;
      font-size: 12px;
    }

    .error {
      margin: 8px 0 0;
      color: var(--app-danger);
    }

    .danger {
      --mat-button-filled-container-color: var(--app-danger);
    }

    @media (max-width: 520px) {
      .tiers {
        grid-template-columns: 1fr;
      }
    }
  `,
})
export class BonusDialog {
  private readonly data = inject<BonusDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<BonusDialog, BillingDocument>);
  private readonly api = inject(BillingApi);

  protected readonly document = this.data.document;
  protected readonly currency = this.document.currency;
  protected readonly selected = signal<number | null>(null);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly account = toSignal(
    this.api.bonuses(this.document.client.id ?? 0).pipe(
      map((data): Remote<BonusAccount> => ({ state: 'ready', data })),
      catchError(() => of<Remote<BonusAccount>>({ state: 'error' })),
    ),
    { initialValue: { state: 'loading' } as Remote<BonusAccount> },
  );

  protected readonly balance = computed(() => {
    const account = this.account();
    return account.state === 'ready' ? account.data.balance : 0;
  });

  protected readonly tiers = computed(() => {
    const account = this.account();
    if (account.state !== 'ready') {
      return [];
    }
    return account.data.tiers.map((tier) => ({
      ...tier,
      preview: bonusPreview(this.document, tier.percent),
      missing: Math.max(0, tier.points - account.data.balance),
    }));
  });

  protected apply(): void {
    const points = this.selected();
    if (points === null || this.saving()) {
      return;
    }
    this.save(this.api.applyBonus(this.document.id, points));
  }

  protected remove(): void {
    if (!this.saving()) {
      this.save(this.api.removeBonus(this.document.id));
    }
  }

  private save(request: ReturnType<BillingApi['applyBonus']>): void {
    this.saving.set(true);
    this.error.set(null);
    request.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: (document) => this.ref.close(document),
      error: (error: HttpErrorResponse) => this.error.set(errorMessage(error)),
    });
  }
}
