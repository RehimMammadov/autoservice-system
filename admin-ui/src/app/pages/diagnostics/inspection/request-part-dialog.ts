import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatAutocompleteModule, MatAutocompleteSelectedEvent } from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { finalize } from 'rxjs';
import { CatalogPart, PartRequest } from '../../../core/api/models';
import { PartsApi } from '../../../core/api/parts.api';
import { errorMessage } from '../../../core/http/problem';

export interface RequestPartDialogData {
  visitId: number;
  plateNumber: string;
  catalog: CatalogPart[];
}

type Source = 'catalog' | 'new';

export function searchCatalog(catalog: CatalogPart[], text: string, limit = 30): CatalogPart[] {
  const query = text.trim().toLowerCase();
  return catalog
    .filter(
      (part) =>
        !query ||
        part.name.toLowerCase().includes(query) ||
        part.partNumber.toLowerCase().includes(query) ||
        (part.brand ?? '').toLowerCase().includes(query) ||
        part.categoryLabel.toLowerCase().includes(query),
    )
    .slice(0, limit);
}

@Component({
  selector: 'app-request-part-dialog',
  imports: [
    ReactiveFormsModule,
    MatAutocompleteModule,
    MatButtonModule,
    MatButtonToggleModule,
    MatDialogModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
  ],
  template: `
    <h2 mat-dialog-title>Request a part · {{ data.plateNumber }}</h2>
    <mat-dialog-content>
      <p class="muted intro">
        The warehouse gets the request in the bell and on the Part requests page, orders the part if it is not in stock
        and hands it over to you.
      </p>
      <mat-button-toggle-group
        class="source"
        [value]="source()"
        (change)="setSource($event.value)"
        aria-label="Where the part comes from"
        hideSingleSelectionIndicator
      >
        <mat-button-toggle value="catalog">From the catalog</mat-button-toggle>
        <mat-button-toggle value="new">Not in the catalog</mat-button-toggle>
      </mat-button-toggle-group>

      <form [formGroup]="form" id="request-part-form" class="grid" (ngSubmit)="submit()">
        @if (source() === 'catalog') {
          <mat-form-field appearance="outline" class="wide">
            <mat-label>Part</mat-label>
            <input
              matInput
              [formControl]="search"
              [matAutocomplete]="list"
              placeholder="Name, number, brand or category"
              cdkFocusInitial
            />
            <mat-icon matSuffix>search</mat-icon>
            <mat-autocomplete #list="matAutocomplete" [displayWith]="label" (optionSelected)="choose($event)">
              @for (part of matches(); track part.id) {
                <mat-option [value]="part">
                  <span class="option">
                    <span>{{ part.name }}</span>
                    <small [class.out]="part.availableQuantity === 0">
                      {{ part.partNumber }} · {{ part.categoryLabel }} ·
                      {{ part.availableQuantity > 0 ? part.availableQuantity + ' available' : 'out of stock' }}
                    </small>
                  </span>
                </mat-option>
              } @empty {
                <mat-option disabled>Nothing found, choose "Not in the catalog"</mat-option>
              }
            </mat-autocomplete>
            @if (submitted() && !selected()) {
              <mat-hint class="error">Choose a part from the list</mat-hint>
            }
          </mat-form-field>
        } @else {
          <mat-form-field appearance="outline" class="wide">
            <mat-label>Part name</mat-label>
            <input matInput formControlName="partName" placeholder="e.g. Engine mount, front left" />
            @if (form.controls.partName.hasError('required')) {
              <mat-error>Write what part is needed</mat-error>
            }
          </mat-form-field>
        }
        <mat-form-field appearance="outline">
          <mat-label>Quantity</mat-label>
          <input matInput type="number" min="1" max="100" formControlName="quantity" />
          @if (form.controls.quantity.invalid) {
            <mat-error>1 - 100</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline" class="wide">
          <mat-label>Comment (optional)</mat-label>
          <textarea
            matInput
            rows="2"
            maxlength="300"
            formControlName="comment"
            placeholder="e.g. original only, needed today"
          ></textarea>
        </mat-form-field>
      </form>
      @if (error(); as message) {
        <p class="error" role="alert">{{ message }}</p>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" mat-dialog-close>Cancel</button>
      <button mat-flat-button type="submit" form="request-part-form" [disabled]="saving()">
        <mat-icon>send</mat-icon>
        Send to warehouse
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .intro {
      margin: 0 0 16px;
      font-size: 13px;
    }

    .source {
      margin-bottom: 16px;
    }

    .grid {
      display: grid;
      grid-template-columns: 1fr 140px;
      gap: 4px 12px;
    }

    .wide {
      grid-column: 1 / -1;
    }

    .option {
      display: flex;
      flex-direction: column;
      line-height: 1.3;

      small {
        font-size: 12px;
        color: var(--app-text-muted);
      }

      small.out {
        color: var(--app-danger);
      }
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
export class RequestPartDialog {
  protected readonly data = inject<RequestPartDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<RequestPartDialog, PartRequest>);
  private readonly api = inject(PartsApi);

  protected readonly source = signal<Source>('catalog');
  protected readonly selected = signal<CatalogPart | null>(null);
  protected readonly saving = signal(false);
  protected readonly submitted = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly search = new FormControl<string | CatalogPart>('', { nonNullable: true });
  protected readonly form = inject(NonNullableFormBuilder).group({
    partName: ['', [Validators.maxLength(100)]],
    quantity: [1, [Validators.required, Validators.min(1), Validators.max(100)]],
    comment: ['', Validators.maxLength(300)],
  });

  private readonly searchText = toSignal(this.search.valueChanges, { initialValue: '' as string | CatalogPart });

  protected readonly matches = computed(() => {
    const value = this.searchText();
    return searchCatalog(this.data.catalog, typeof value === 'string' ? value : value.name);
  });

  constructor() {
    this.search.valueChanges.pipe(takeUntilDestroyed()).subscribe((value) => {
      if (typeof value === 'string') {
        this.selected.set(null);
      }
    });
  }

  protected readonly label = (part: CatalogPart | string | null): string =>
    part && typeof part !== 'string' ? `${part.name} · ${part.partNumber}` : (part ?? '');

  protected setSource(source: Source): void {
    this.source.set(source);
    this.submitted.set(false);
    const name = this.form.controls.partName;
    name.setValidators(source === 'new' ? [Validators.required, Validators.maxLength(100)] : Validators.maxLength(100));
    name.updateValueAndValidity();
  }

  protected choose(event: MatAutocompleteSelectedEvent): void {
    this.selected.set(event.option.value as CatalogPart);
  }

  protected submit(): void {
    this.submitted.set(true);
    const part = this.source() === 'catalog' ? this.selected() : null;
    if (this.form.invalid || this.saving() || (this.source() === 'catalog' && !part)) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    this.saving.set(true);
    this.error.set(null);
    this.api
      .requestPart({
        visitId: this.data.visitId,
        plateNumber: this.data.plateNumber,
        partId: part?.id ?? null,
        partName: part ? null : value.partName.trim(),
        quantity: value.quantity,
        comment: value.comment.trim() || null,
      })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (request) => this.ref.close(request),
        error: (error: HttpErrorResponse) => this.error.set(errorMessage(error)),
      });
  }
}
