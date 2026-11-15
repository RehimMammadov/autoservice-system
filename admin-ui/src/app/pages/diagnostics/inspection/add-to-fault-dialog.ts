import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { finalize } from 'rxjs';
import { DiagnosticsApi } from '../../../core/api/diagnostics.api';
import { Fault, PartRequest } from '../../../core/api/models';
import { errorMessage } from '../../../core/http/problem';

export interface AddToFaultDialogData {
  inspectionId: number;
  request: PartRequest;
  faults: Fault[];
}

@Component({
  selector: 'app-add-to-fault-dialog',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
  ],
  template: `
    <h2 mat-dialog-title>Add to a fault</h2>
    <mat-dialog-content>
      <p class="part">
        <strong>{{ data.request.partName }}</strong>
        <span class="muted">{{ data.request.partNumber }} · request #{{ data.request.id }}</span>
      </p>
      <form [formGroup]="form" id="add-to-fault-form" class="grid" (ngSubmit)="submit()">
        <mat-form-field appearance="outline">
          <mat-label>Fault</mat-label>
          <mat-select formControlName="faultId">
            @for (fault of data.faults; track fault.id) {
              <mat-option [value]="fault.id">{{ fault.title }}</mat-option>
            }
          </mat-select>
          @if (form.controls.faultId.hasError('required')) {
            <mat-error>Choose the fault</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Quantity</mat-label>
          <input matInput type="number" min="1" max="100" formControlName="quantity" />
          @if (form.controls.quantity.invalid) {
            <mat-error>1 - 100</mat-error>
          }
        </mat-form-field>
      </form>
      <p class="muted note">
        The part goes into the estimate. When the inspection is completed it is reserved for this repair and the
        request closes by itself.
      </p>
      @if (error(); as message) {
        <p class="error" role="alert">{{ message }}</p>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" mat-dialog-close>Cancel</button>
      <button mat-flat-button type="submit" form="add-to-fault-form" [disabled]="saving()">
        <mat-icon>add</mat-icon>
        Add to fault
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .part {
      display: flex;
      flex-direction: column;
      gap: 2px;
      margin: 0 0 16px;

      span {
        font-size: 12px;
      }
    }

    .grid {
      display: grid;
      grid-template-columns: 1fr 120px;
      gap: 4px 12px;
    }

    .note {
      margin: 4px 0 0;
      font-size: 12px;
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
export class AddToFaultDialog {
  protected readonly data = inject<AddToFaultDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<AddToFaultDialog, Fault>);
  private readonly api = inject(DiagnosticsApi);

  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  private readonly builder = inject(NonNullableFormBuilder);

  protected readonly form = this.builder.group({
    faultId: this.builder.control<number | null>(
      this.data.faults.length === 1 ? this.data.faults[0].id : null,
      Validators.required,
    ),
    quantity: [this.data.request.quantity, [Validators.required, Validators.min(1), Validators.max(100)]],
  });

  protected submit(): void {
    const { faultId, quantity } = this.form.getRawValue();
    if (this.form.invalid || this.saving() || faultId === null) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.error.set(null);
    this.api
      .addFaultPart(this.data.inspectionId, faultId, {
        partNumber: this.data.request.partNumber ?? '',
        partName: this.data.request.partName,
        quantity,
      })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (fault) => this.ref.close(fault),
        error: (error: HttpErrorResponse) => this.error.set(errorMessage(error)),
      });
  }
}
