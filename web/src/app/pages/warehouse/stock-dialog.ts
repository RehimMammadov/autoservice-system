import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Observable, catchError, finalize, of } from 'rxjs';
import { PartsApi } from '../../core/api/parts.api';
import { StockPart, SupplierOffer } from '../../core/api/models';
import { errorMessage } from '../../core/http/problem';

export type StockAction = 'delivery' | 'writeoff' | 'order';

export interface StockDialogData {
  action: StockAction;
  part: StockPart;
}

const TITLES: Record<StockAction, string> = {
  delivery: 'Receive delivery',
  writeoff: 'Write off',
  order: 'Order from supplier',
};

@Component({
  selector: 'app-stock-dialog',
  imports: [
    CurrencyPipe,
    ReactiveFormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  template: `
    <h2 mat-dialog-title>{{ title }}</h2>
    <mat-dialog-content>
      <p class="part">
        <strong>{{ data.part.partNumber }}</strong> · {{ data.part.name }}
        <br />
        <span class="muted">
          In stock {{ data.part.stockQuantity }}, reserved {{ data.part.reservedQuantity }},
          available {{ data.part.availableQuantity }}, minimum {{ data.part.minStockLevel }}
        </span>
      </p>
      <form [formGroup]="form" id="stock-form" (ngSubmit)="submit()">
        <mat-form-field appearance="outline" class="full">
          <mat-label>Quantity</mat-label>
          <input matInput type="number" min="1" formControlName="quantity" cdkFocusInitial />
          @if (data.action === 'writeoff') {
            <mat-hint>Up to {{ data.part.availableQuantity }} (reserved parts cannot be written off)</mat-hint>
          }
          @if (form.controls.quantity.invalid) {
            <mat-error>{{ quantityError() }}</mat-error>
          }
        </mat-form-field>
        @if (data.action === 'order') {
          <mat-form-field appearance="outline" class="full">
            <mat-label>Supplier</mat-label>
            <mat-select formControlName="supplierId">
              <mat-option [value]="null">Cheapest active supplier</mat-option>
              @for (offer of offers(); track offer.supplierId) {
                <mat-option [value]="offer.supplierId" [disabled]="!offer.supplierActive">
                  {{ offer.supplierName }} · {{ offer.price | currency: 'AZN' : 'symbol-narrow' }} ·
                  {{ offer.deliveryDays }} day(s)
                </mat-option>
              }
            </mat-select>
          </mat-form-field>
          @if (noOffers()) {
            <p class="error">No supplier sells this part yet. Edit the part and choose its supplier company first.</p>
          }
          @if (orderTotal(); as total) {
            <p class="muted">Approximate total: {{ total | currency: 'AZN' : 'symbol-narrow' }}</p>
          }
        }
      </form>
      @if (error(); as message) {
        <p class="error" role="alert">{{ message }}</p>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" mat-dialog-close>Back</button>
      <button mat-flat-button type="submit" form="stock-form" [disabled]="saving()">{{ title }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    .part {
      margin: 0 0 16px;
    }

    .full {
      width: 100%;
    }

    .error {
      margin: 8px 0 0;
      color: var(--app-danger);
    }
  `,
})
export class StockDialog {
  protected readonly data = inject<StockDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<StockDialog, boolean>);
  private readonly api = inject(PartsApi);

  protected readonly title = TITLES[this.data.action];
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  private readonly maxQuantity =
    this.data.action === 'writeoff' ? Math.max(this.data.part.availableQuantity, 0) : 10000;

  protected readonly form = inject(NonNullableFormBuilder).group({
    quantity: [
      this.data.action === 'order' ? Math.max(this.data.part.reorderQuantity, 1) : 1,
      [Validators.required, Validators.min(1), Validators.max(this.maxQuantity)],
    ],
    supplierId: [null as number | null],
  });

  private readonly offerList = toSignal<SupplierOffer[] | null>(
    this.data.action === 'order'
      ? this.api.offers(this.data.part.id).pipe(catchError(() => of<SupplierOffer[]>([])))
      : of<SupplierOffer[]>([]),
    { initialValue: null },
  );
  protected readonly offers = computed(() => this.offerList() ?? []);
  protected readonly noOffers = computed(() => this.offerList()?.length === 0);

  private readonly formValue = toSignal(this.form.valueChanges, { initialValue: this.form.getRawValue() });

  protected readonly orderTotal = computed(() => {
    const value = this.formValue();
    const offers = this.offers();
    const offer = value.supplierId
      ? offers.find((candidate) => candidate.supplierId === value.supplierId)
      : [...offers].filter((candidate) => candidate.supplierActive).sort((a, b) => a.price - b.price)[0];
    return offer && value.quantity ? offer.price * value.quantity : null;
  });

  protected quantityError(): string {
    const control = this.form.controls.quantity;
    if (control.hasError('max')) {
      return `At most ${this.maxQuantity}`;
    }
    return 'At least 1';
  }

  protected submit(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    const { quantity, supplierId } = this.form.getRawValue();
    const request: Observable<unknown> =
      this.data.action === 'order'
        ? this.api.createOrder(this.data.part.id, quantity, supplierId)
        : this.api.changeStock(this.data.part.id, this.data.action === 'delivery' ? quantity : -quantity);
    this.saving.set(true);
    this.error.set(null);
    request.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: () => this.ref.close(true),
      error: (error: HttpErrorResponse) => this.error.set(errorMessage(error)),
    });
  }
}
