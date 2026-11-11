import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatAutocompleteModule } from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { catchError, finalize, of } from 'rxjs';
import { PartGroupInfo, SparePartRequest, StockPart, Supplier, SupplierOffer } from '../../core/api/models';
import { PartsApi } from '../../core/api/parts.api';
import { errorMessage } from '../../core/http/problem';

export interface PartDialogData {
  part: StockPart | null;
  groups: PartGroupInfo[];
  suppliers: Supplier[];
  brands: string[];
}

const PART_NUMBER = /^[A-Za-z0-9-]{3,30}$/;

@Component({
  selector: 'app-part-dialog',
  imports: [
    ReactiveFormsModule,
    MatAutocompleteModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  template: `
    <h2 mat-dialog-title>{{ data.part ? 'Edit ' + data.part.partNumber : 'Add part' }}</h2>
    <mat-dialog-content>
      <form [formGroup]="form" id="part-form" class="grid" (ngSubmit)="submit()">
        <mat-form-field appearance="outline">
          <mat-label>Part number</mat-label>
          <input matInput formControlName="partNumber" class="upper" cdkFocusInitial />
          @if (form.controls.partNumber.hasError('pattern')) {
            <mat-error>3-30 letters, digits or dashes</mat-error>
          } @else if (form.controls.partNumber.hasError('required')) {
            <mat-error>Part number is required</mat-error>
          }
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Name</mat-label>
          <input matInput formControlName="name" maxlength="100" />
          @if (form.controls.name.hasError('required')) {
            <mat-error>Name is required</mat-error>
          }
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Category</mat-label>
          <mat-select formControlName="group">
            @for (group of data.groups; track group.group) {
              <mat-option [value]="group.group">{{ group.label }}</mat-option>
            }
          </mat-select>
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Subcategory</mat-label>
          <mat-select formControlName="category">
            @for (category of subcategories(); track category.code) {
              <mat-option [value]="category.code">{{ category.label }}</mat-option>
            }
          </mat-select>
          @if (form.controls.category.hasError('required')) {
            <mat-error>Choose a subcategory</mat-error>
          }
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Brand</mat-label>
          <input matInput formControlName="brand" maxlength="50" [matAutocomplete]="brandList" />
          <mat-autocomplete #brandList="matAutocomplete">
            @for (brand of brandOptions(); track brand) {
              <mat-option [value]="brand">{{ brand }}</mat-option>
            }
          </mat-autocomplete>
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Supplier company</mat-label>
          <mat-select formControlName="supplierId">
            <mat-option [value]="null">Not set</mat-option>
            @for (supplier of data.suppliers; track supplier.id) {
              <mat-option [value]="supplier.id" [disabled]="!supplier.active">
                {{ supplier.name }} · {{ supplier.deliveryDays }} day(s)
              </mat-option>
            }
          </mat-select>
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Sale price, AZN</mat-label>
          <input matInput type="number" min="0" step="0.01" formControlName="price" />
          @if (form.controls.price.invalid) {
            <mat-error>0 or more</mat-error>
          }
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Purchase price, AZN</mat-label>
          <input matInput type="number" min="0" step="0.01" formControlName="purchasePrice" />
          @if (form.controls.supplierId.value === null) {
            <mat-hint>Choose a supplier first</mat-hint>
          } @else if (form.controls.purchasePrice.value === null) {
            <mat-hint>Empty: 75% of the sale price</mat-hint>
          }
          @if (form.controls.purchasePrice.invalid) {
            <mat-error>0 or more</mat-error>
          }
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>In stock</mat-label>
          <input matInput type="number" min="0" formControlName="stockQuantity" />
          @if (data.part && data.part.reservedQuantity > 0) {
            <mat-hint>{{ data.part.reservedQuantity }} reserved, cannot go lower</mat-hint>
          }
          @if (form.controls.stockQuantity.invalid) {
            <mat-error>0 or more</mat-error>
          }
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Minimum level</mat-label>
          <input matInput type="number" min="0" formControlName="minStockLevel" />
          <mat-hint>Below it a supplier order is created</mat-hint>
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Reorder quantity</mat-label>
          <input matInput type="number" min="1" formControlName="reorderQuantity" />
          @if (form.controls.reorderQuantity.invalid) {
            <mat-error>1 or more</mat-error>
          }
        </mat-form-field>
      </form>
      @if (error(); as message) {
        <p class="error" role="alert">{{ message }}</p>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" mat-dialog-close>Back</button>
      <button mat-flat-button type="submit" form="part-form" [disabled]="saving()">
        {{ data.part ? 'Save' : 'Add part' }}
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .grid {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: 12px 16px;
      padding-top: 8px;
    }

    .upper {
      text-transform: uppercase;
    }

    .error {
      margin: 8px 0 0;
      color: var(--app-danger);
    }

    @media (max-width: 600px) {
      .grid {
        grid-template-columns: 1fr;
      }
    }
  `,
})
export class PartDialog {
  protected readonly data = inject<PartDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<PartDialog, StockPart>);
  private readonly api = inject(PartsApi);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  private readonly part = this.data.part;

  protected readonly form = this.fb.group({
    partNumber: [this.part?.partNumber ?? '', [Validators.required, Validators.pattern(PART_NUMBER)]],
    name: [this.part?.name ?? '', [Validators.required, Validators.maxLength(100)]],
    group: [this.part?.group ?? this.data.groups[0]?.group ?? 'OTHER', Validators.required],
    category: [this.part?.category ?? '', Validators.required],
    brand: [this.part?.brand ?? '', Validators.maxLength(50)],
    supplierId: this.fb.control<number | null>(this.part?.supplierId ?? null),
    price: this.fb.control<number | null>(this.part?.price ?? null, [Validators.required, Validators.min(0)]),
    purchasePrice: this.fb.control<number | null>({ value: null, disabled: !this.part?.supplierId }, Validators.min(0)),
    stockQuantity: this.fb.control<number | null>(this.part?.stockQuantity ?? 0, [
      Validators.required,
      Validators.min(this.part?.reservedQuantity ?? 0),
    ]),
    minStockLevel: this.fb.control<number | null>(this.part?.minStockLevel ?? 0, Validators.min(0)),
    reorderQuantity: this.fb.control<number | null>(this.part?.reorderQuantity ?? 10, Validators.min(1)),
  });

  private readonly group = toSignal(this.form.controls.group.valueChanges, {
    initialValue: this.form.controls.group.value,
  });
  private readonly brandText = toSignal(this.form.controls.brand.valueChanges, {
    initialValue: this.form.controls.brand.value,
  });

  protected readonly subcategories = computed(
    () => this.data.groups.find((group) => group.group === this.group())?.categories ?? [],
  );
  protected readonly brandOptions = computed(() => {
    const text = this.brandText().trim().toLowerCase();
    return this.data.brands.filter((brand) => brand.toLowerCase().includes(text));
  });

  private offers: SupplierOffer[] = [];

  constructor() {
    if (this.part) {
      this.api
        .offers(this.part.id)
        .pipe(catchError(() => of<SupplierOffer[]>([])), takeUntilDestroyed())
        .subscribe((offers) => {
          this.offers = offers;
          this.fillPurchasePrice(this.form.controls.supplierId.value);
        });
    }
    this.form.controls.supplierId.valueChanges.pipe(takeUntilDestroyed()).subscribe((supplierId) => {
      const purchase = this.form.controls.purchasePrice;
      if (supplierId === null) {
        purchase.setValue(null);
        purchase.disable();
      } else {
        purchase.enable();
        this.fillPurchasePrice(supplierId);
      }
    });
    this.form.controls.group.valueChanges.pipe(takeUntilDestroyed()).subscribe((group) => {
      const categories = this.data.groups.find((item) => item.group === group)?.categories ?? [];
      const current = this.form.controls.category.value;
      if (!categories.some((category) => category.code === current)) {
        this.form.controls.category.setValue(categories.length === 1 ? categories[0].code : '');
      }
    });
  }

  private fillPurchasePrice(supplierId: number | null): void {
    const offer = this.offers.find((item) => item.supplierId === supplierId);
    this.form.controls.purchasePrice.setValue(offer ? offer.price : null);
  }

  protected submit(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    const request: SparePartRequest = {
      partNumber: value.partNumber.trim().toUpperCase(),
      name: value.name.trim(),
      category: value.category,
      brand: value.brand.trim() || null,
      supplierId: value.supplierId,
      purchasePrice: value.supplierId === null ? null : value.purchasePrice,
      price: value.price ?? 0,
      stockQuantity: value.stockQuantity ?? 0,
      minStockLevel: value.minStockLevel ?? 0,
      reorderQuantity: value.reorderQuantity ?? 10,
    };
    this.saving.set(true);
    this.error.set(null);
    (this.part ? this.api.update(this.part.id, request) : this.api.create(request))
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (saved) => this.ref.close(saved),
        error: (error: HttpErrorResponse) => this.error.set(errorMessage(error)),
      });
  }
}
