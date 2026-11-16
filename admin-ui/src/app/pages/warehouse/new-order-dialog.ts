import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatAutocompleteModule } from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Observable, catchError, finalize, of } from 'rxjs';
import { PartGroupInfo, StockPart, Supplier, SupplierOffer, SupplierOrder } from '../../core/api/models';
import { PartsApi } from '../../core/api/parts.api';
import { errorMessage } from '../../core/http/problem';

const DEFAULT_PURCHASE_SHARE = 0.75;
const PART_NUMBER = /^[A-Za-z0-9-]{3,30}$/;

type Mode = 'existing' | 'new';

export interface NewOrderDialogData {
  partId: number | null;
  name: string;
  quantity: number;
}

@Component({
  selector: 'app-new-order-dialog',
  imports: [
    CurrencyPipe,
    ReactiveFormsModule,
    MatAutocompleteModule,
    MatButtonModule,
    MatButtonToggleModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  template: `
    <h2 mat-dialog-title>New supplier order</h2>
    <mat-dialog-content>
      <mat-button-toggle-group
        class="mode"
        [value]="mode()"
        (change)="setMode($event.value)"
        aria-label="Which part to order"
        hideSingleSelectionIndicator
      >
        <mat-button-toggle value="existing">Part from the list</mat-button-toggle>
        <mat-button-toggle value="new">Add new part</mat-button-toggle>
      </mat-button-toggle-group>

      <form [formGroup]="form" id="new-order-form" class="grid" (ngSubmit)="submit()">
        @if (mode() === 'existing') {
          <mat-form-field appearance="outline" class="wide">
            <mat-label>Part</mat-label>
            <input
              matInput
              [formControl]="search"
              [matAutocomplete]="partList"
              placeholder="Part number, name or brand"
            />
            <mat-autocomplete
              #partList="matAutocomplete"
              [displayWith]="partLabel"
              (optionSelected)="choose($event.option.value)"
            >
              @for (part of matches(); track part.id) {
                <mat-option [value]="part">
                  {{ part.partNumber }} · {{ part.name }}
                  <small class="muted">({{ part.stockQuantity }} in stock)</small>
                </mat-option>
              } @empty {
                <mat-option disabled>Not in the list, switch to "New part"</mat-option>
              }
            </mat-autocomplete>
          </mat-form-field>
          @if (submitted() && !selected()) {
            <p class="wide error">Choose a part</p>
          }
          @if (selected(); as part) {
            <p class="wide muted part-info">
              {{ part.categoryLabel }} · {{ part.brand ?? 'No brand' }} · sale price
              {{ part.price | currency: 'AZN' : 'symbol-narrow' }} · in stock {{ part.stockQuantity }}, reserved
              {{ part.reservedQuantity }}
            </p>
          }
        } @else {
          <ng-container formGroupName="part">
            <mat-form-field appearance="outline">
              <mat-label>Part number</mat-label>
              <input matInput formControlName="partNumber" class="upper" placeholder="e.g. 24-186735" />
              @if (newPart.partNumber.hasError('pattern')) {
                <mat-error>3-30 letters, digits or dashes</mat-error>
              } @else if (newPart.partNumber.hasError('required')) {
                <mat-error>Part number is required</mat-error>
              }
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>Name</mat-label>
              <input matInput formControlName="name" maxlength="100" placeholder="e.g. Bilstein B8 rear shock absorber" />
              @if (newPart.name.hasError('required')) {
                <mat-error>Name is required</mat-error>
              }
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>Category</mat-label>
              <mat-select formControlName="group">
                @for (group of groups(); track group.group) {
                  <mat-option [value]="group.group">{{ group.label }}</mat-option>
                }
              </mat-select>
              @if (newPart.group.hasError('required')) {
                <mat-error>Choose a category</mat-error>
              }
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>Subcategory</mat-label>
              <mat-select formControlName="category">
                @for (category of subcategories(); track category.code) {
                  <mat-option [value]="category.code">{{ category.label }}</mat-option>
                }
              </mat-select>
              @if (newPart.category.hasError('required')) {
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
              <mat-label>Sale price, AZN</mat-label>
              <input matInput type="number" min="0" step="0.01" formControlName="price" />
              @if (newPart.price.invalid) {
                <mat-error>0 or more</mat-error>
              }
            </mat-form-field>
          </ng-container>
        }

        <mat-form-field appearance="outline">
          <mat-label>Supplier</mat-label>
          <mat-select formControlName="supplierId">
            @for (supplier of activeSuppliers(); track supplier.id) {
              <mat-option [value]="supplier.id">
                {{ supplier.name }} · {{ deliveryDays(supplier) }} day(s)
                @if (offerOf(supplier.id); as offer) {
                  · {{ offer.price | currency: 'AZN' : 'symbol-narrow' }}
                }
              </mat-option>
            }
          </mat-select>
          @if (form.controls.supplierId.hasError('required')) {
            <mat-error>Choose a supplier</mat-error>
          }
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Quantity</mat-label>
          <input matInput type="number" min="1" formControlName="quantity" />
          @if (form.controls.quantity.invalid) {
            <mat-error>1 - 10000</mat-error>
          }
        </mat-form-field>

        <mat-form-field appearance="outline">
          <mat-label>Purchase price per unit, AZN</mat-label>
          <input matInput type="number" min="0" step="0.01" formControlName="unitPrice" />
          <mat-hint>What we pay the supplier. Suggested: 75% of the sale price</mat-hint>
          @if (form.controls.unitPrice.hasError('required')) {
            <mat-error>Purchase price is required</mat-error>
          } @else if (form.controls.unitPrice.invalid) {
            <mat-error>0 or more</mat-error>
          }
        </mat-form-field>

        <div class="total">
          @if (total() !== null) {
            <span class="total-label">Total to pay the supplier</span>
            <strong class="total-value">{{ total() | currency: 'AZN' : 'symbol-narrow' }}</strong>
          }
        </div>

        @if (mode() === 'new') {
          <p class="wide muted">
            The part is added to the spare parts list with zero stock and shown as ordered. After the delivery is
            received the stock grows by the ordered quantity.
          </p>
        }
      </form>
      @if (error(); as message) {
        <p class="error" role="alert">{{ message }}</p>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" mat-dialog-close>Back</button>
      <button mat-flat-button type="submit" form="new-order-form" [disabled]="saving()">Place order</button>
    </mat-dialog-actions>
  `,
  styles: `
    .mode {
      margin-bottom: 16px;
    }

    .grid {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: 12px 16px;
    }

    .wide {
      grid-column: 1 / -1;
    }

    .upper {
      text-transform: uppercase;
    }

    .part-info {
      margin: -8px 0 4px;
      font-size: 13px;
    }

    .total {
      display: flex;
      flex-direction: column;
      justify-content: center;
      gap: 2px;
      height: 56px;
      padding: 0 16px;
      border-radius: var(--app-radius-sm);
      background: var(--app-surface-muted);

      &:empty {
        background: transparent;
      }
    }

    .total-label {
      font-size: 12px;
      color: var(--app-text-muted);
    }

    .total-value {
      font-size: 18px;
      font-weight: 600;
      font-variant-numeric: tabular-nums;
    }

    .error {
      margin: 0;
      color: var(--app-danger);
    }

    @media (max-width: 600px) {
      .grid {
        grid-template-columns: 1fr;
      }
    }
  `,
})
export class NewOrderDialog {
  private readonly ref = inject(MatDialogRef<NewOrderDialog, SupplierOrder>);
  private readonly data = inject<NewOrderDialogData | null>(MAT_DIALOG_DATA, { optional: true });
  private readonly api = inject(PartsApi);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly mode = signal<Mode>('existing');
  protected readonly saving = signal(false);
  protected readonly submitted = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly selected = signal<StockPart | null>(null);
  private readonly offers = signal<SupplierOffer[]>([]);

  protected readonly search = new FormControl<string | StockPart>('', { nonNullable: true });
  protected readonly form = this.fb.group({
    part: this.fb.group({
      partNumber: ['', [Validators.required, Validators.pattern(PART_NUMBER)]],
      name: ['', [Validators.required, Validators.maxLength(100)]],
      group: ['', Validators.required],
      category: ['', Validators.required],
      brand: ['', Validators.maxLength(50)],
      price: this.fb.control<number | null>(null, [Validators.required, Validators.min(0)]),
    }),
    supplierId: this.fb.control<number | null>(null, Validators.required),
    quantity: this.fb.control<number | null>(1, [Validators.required, Validators.min(1), Validators.max(10000)]),
    unitPrice: this.fb.control<number | null>(null, [Validators.required, Validators.min(0)]),
  });
  protected readonly newPart = this.form.controls.part.controls;

  private readonly parts = toSignal(this.api.parts().pipe(catchError(() => of<StockPart[]>([]))), {
    initialValue: [] as StockPart[],
  });
  private readonly suppliers = toSignal(this.api.suppliers().pipe(catchError(() => of<Supplier[]>([]))), {
    initialValue: [] as Supplier[],
  });
  protected readonly groups = toSignal(this.api.categories().pipe(catchError(() => of<PartGroupInfo[]>([]))), {
    initialValue: [] as PartGroupInfo[],
  });
  private readonly searchText = toSignal(this.search.valueChanges, { initialValue: '' as string | StockPart });
  private readonly formValue = toSignal(this.form.valueChanges, { initialValue: this.form.getRawValue() });

  protected readonly activeSuppliers = computed(() => this.suppliers().filter((supplier) => supplier.active));

  protected readonly subcategories = computed(
    () => this.groups().find((group) => group.group === this.formValue().part?.group)?.categories ?? [],
  );

  protected readonly brandOptions = computed(() => {
    const text = (this.formValue().part?.brand ?? '').trim().toLowerCase();
    const brands = [...new Set(this.parts().map((part) => part.brand).filter((brand): brand is string => !!brand))];
    return brands.filter((brand) => brand.toLowerCase().includes(text)).sort((a, b) => a.localeCompare(b));
  });

  protected readonly matches = computed(() => {
    const value = this.searchText();
    const text = (typeof value === 'string' ? value : value.partNumber).trim().toLowerCase();
    return this.parts()
      .filter(
        (part) =>
          !text ||
          part.partNumber.toLowerCase().includes(text) ||
          part.name.toLowerCase().includes(text) ||
          (part.brand ?? '').toLowerCase().includes(text),
      )
      .slice(0, 30);
  });

  protected readonly total = computed(() => {
    const value = this.formValue();
    const unitPrice = value.unitPrice;
    return value.quantity && unitPrice !== null && unitPrice !== undefined ? value.quantity * unitPrice : null;
  });

  constructor() {
    this.form.controls.part.disable();
    this.prefill();
    this.form.controls.supplierId.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => this.fillPrice());
    this.newPart.group.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => this.newPart.category.setValue(''));
    this.newPart.price.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => {
      if (this.mode() === 'new' && !this.form.controls.unitPrice.dirty) {
        this.form.controls.unitPrice.setValue(this.defaultUnitPrice());
      }
    });
  }

  private prefill(): void {
    const data = this.data;
    if (!data) {
      return;
    }
    if (data.partId === null) {
      this.setMode('new');
      this.newPart.name.setValue(data.name);
      this.form.controls.quantity.setValue(data.quantity);
      return;
    }
    let done = false;
    effect(() => {
      const part = this.parts().find((candidate) => candidate.id === data.partId);
      if (part && !done) {
        done = true;
        this.search.setValue(part);
        this.choose(part);
        this.form.controls.quantity.setValue(Math.max(data.quantity, part.reorderQuantity));
      }
    });
  }

  protected readonly partLabel = (part: StockPart | string | null): string =>
    part && typeof part !== 'string' ? `${part.partNumber} · ${part.name}` : (part ?? '');

  protected setMode(mode: Mode): void {
    this.mode.set(mode);
    this.submitted.set(false);
    this.error.set(null);
    this.offers.set([]);
    this.form.controls.unitPrice.markAsPristine();
    if (mode === 'new') {
      this.form.controls.part.enable();
      this.form.controls.unitPrice.setValue(this.defaultUnitPrice());
    } else {
      this.form.controls.unitPrice.setValue(null);
      this.form.controls.part.disable();
      const part = this.selected();
      if (part) {
        this.choose(part);
      }
    }
  }

  protected choose(part: StockPart): void {
    this.selected.set(part);
    this.form.patchValue({ quantity: Math.max(part.reorderQuantity, 1) }, { emitEvent: false });
    this.api
      .offers(part.id)
      .pipe(catchError(() => of<SupplierOffer[]>([])))
      .subscribe((offers) => {
        this.offers.set(offers);
        const current = this.form.controls.supplierId.value;
        const supplierId = current ?? part.supplierId ?? this.cheapest(offers)?.supplierId ?? null;
        this.form.controls.supplierId.setValue(supplierId, { emitEvent: false });
        this.fillPrice();
      });
  }

  protected offerOf(supplierId: number): SupplierOffer | undefined {
    return this.offers().find((offer) => offer.supplierId === supplierId);
  }

  protected deliveryDays(supplier: Supplier): number {
    return this.offerOf(supplier.id)?.deliveryDays ?? supplier.deliveryDays;
  }

  protected submit(): void {
    this.submitted.set(true);
    const part = this.selected();
    if (this.form.invalid || this.saving() || (this.mode() === 'existing' && !part)) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    const request: Observable<SupplierOrder> =
      this.mode() === 'new'
        ? this.api.orderNewPart({
            partNumber: value.part.partNumber.trim().toUpperCase(),
            name: value.part.name.trim(),
            category: value.part.category,
            brand: value.part.brand.trim() || null,
            price: value.part.price ?? 0,
            supplierId: value.supplierId ?? 0,
            quantity: value.quantity ?? 1,
            unitPrice: value.unitPrice,
          })
        : this.api.createOrder(part!.id, value.quantity ?? 1, value.supplierId, value.unitPrice);
    this.saving.set(true);
    this.error.set(null);
    request.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: (order) => this.ref.close(order),
      error: (error: HttpErrorResponse) => this.error.set(errorMessage(error)),
    });
  }

  private defaultUnitPrice(): number | null {
    const price = this.mode() === 'new' ? this.newPart.price.value : this.selected()?.price;
    return price === null || price === undefined ? null : Math.round(price * DEFAULT_PURCHASE_SHARE * 100) / 100;
  }

  private fillPrice(): void {
    if (this.mode() === 'new') {
      return;
    }
    const part = this.selected();
    const supplierId = this.form.controls.supplierId.value;
    if (!part || supplierId === null) {
      return;
    }
    const offer = this.offerOf(supplierId);
    this.form.controls.unitPrice.setValue(offer ? offer.price : this.defaultUnitPrice());
    this.form.controls.unitPrice.markAsPristine();
  }

  private cheapest(offers: SupplierOffer[]): SupplierOffer | undefined {
    return [...offers].filter((offer) => offer.supplierActive).sort((a, b) => a.price - b.price)[0];
  }
}
