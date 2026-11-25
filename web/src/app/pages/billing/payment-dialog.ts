import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { finalize } from 'rxjs';
import { BillingApi } from '../../core/api/billing.api';
import { BillingDocument, PAYMENT_METHODS, PaymentMethod } from '../../core/api/models';
import { errorMessage } from '../../core/http/problem';
import { humanize } from '../../core/ui/labels';
import { bonusesFor } from './bonus';

export interface PaymentDialogData {
  document: BillingDocument;
  prepayment: boolean;
  maxAmount: number;
}

const ICONS: Record<PaymentMethod, string> = {
  CASH: 'payments',
  CARD: 'credit_card',
  TRANSFER: 'account_balance',
};

@Component({
  selector: 'app-payment-dialog',
  imports: [
    CurrencyPipe,
    ReactiveFormsModule,
    MatButtonModule,
    MatButtonToggleModule,
    MatDialogModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
  ],
  template: `
    <h2 mat-dialog-title>{{ data.prepayment ? 'Prepayment' : 'Payment' }} · {{ data.document.number }}</h2>
    <mat-dialog-content>
      <dl class="facts">
        <div><dt>Client</dt><dd>{{ data.document.client.name }}</dd></div>
        <div><dt>Car</dt><dd>{{ data.document.car.plateNumber }}</dd></div>
        <div><dt>Total</dt><dd>{{ data.document.total | currency: currency : 'symbol-narrow' }}</dd></div>
        <div>
          <dt>{{ data.prepayment ? 'Prepayment left' : 'Amount due' }}</dt>
          <dd>{{ data.maxAmount | currency: currency : 'symbol-narrow' }}</dd>
        </div>
      </dl>
      <form [formGroup]="form" id="payment-form" (ngSubmit)="submit()">
        <mat-form-field appearance="outline" class="full">
          <mat-label>Amount, {{ currency }}</mat-label>
          <input matInput type="number" step="0.01" formControlName="amount" cdkFocusInitial />
          @if (form.controls.amount.invalid) {
            <mat-error>From 0.01 to {{ data.maxAmount }}</mat-error>
          }
        </mat-form-field>
        <mat-button-toggle-group formControlName="method" aria-label="Payment method" class="methods">
          @for (method of methods; track method) {
            <mat-button-toggle [value]="method">
              <mat-icon>{{ icons[method] }}</mat-icon>
              {{ humanize(method) }}
            </mat-button-toggle>
          }
        </mat-button-toggle-group>
      </form>
      @if (!data.prepayment && data.document.client.id !== null) {
        <p class="muted note">When the invoice is paid in full the client earns {{ earns }} bonuses.</p>
      }
      <p class="muted note">The payment is only recorded here, no money is charged.</p>
      @if (error(); as message) {
        <p class="error" role="alert">{{ message }}</p>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" mat-dialog-close>Back</button>
      <button mat-flat-button type="submit" form="payment-form" [disabled]="saving()">
        Record {{ data.prepayment ? 'prepayment' : 'payment' }}
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .facts {
      margin-bottom: 20px;
      grid-template-columns: repeat(2, minmax(0, 1fr));
    }

    .full {
      width: 100%;
    }

    .methods {
      width: 100%;

      mat-button-toggle {
        flex: 1;
      }

      mat-icon {
        margin-right: 6px;
        vertical-align: middle;
      }
    }

    .note {
      margin: 16px 0 0;
      font-size: 12px;
    }

    .error {
      margin: 8px 0 0;
      color: var(--app-danger);
    }
  `,
})
export class PaymentDialog {
  protected readonly data = inject<PaymentDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<PaymentDialog, BillingDocument>);
  private readonly api = inject(BillingApi);

  protected readonly methods = PAYMENT_METHODS;
  protected readonly icons = ICONS;
  protected readonly humanize = humanize;
  protected readonly currency = this.data.document.currency;
  protected readonly earns = bonusesFor(this.data.document.total);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    amount: [
      this.data.maxAmount,
      [Validators.required, Validators.min(0.01), Validators.max(this.data.maxAmount)],
    ],
    method: ['CARD' as PaymentMethod, Validators.required],
  });

  protected submit(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    const { amount, method } = this.form.getRawValue();
    const rounded = Math.round(amount * 100) / 100;
    const request = this.data.prepayment
      ? this.api.prepay(this.data.document.visitId, rounded, method)
      : this.api.pay(this.data.document.id, rounded, method);
    this.saving.set(true);
    this.error.set(null);
    request.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: (document) => this.ref.close(document),
      error: (error: HttpErrorResponse) => this.error.set(errorMessage(error)),
    });
  }
}
