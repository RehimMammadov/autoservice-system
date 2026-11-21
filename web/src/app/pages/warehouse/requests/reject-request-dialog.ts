import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { PartRequest } from '../../../core/api/models';

@Component({
  selector: 'app-reject-request-dialog',
  imports: [ReactiveFormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>Reject request #{{ data.id }}</h2>
    <mat-dialog-content>
      <p class="muted intro">{{ data.partName }} × {{ data.quantity }} for {{ data.requestedBy }}, visit #{{ data.visitId }}</p>
      <form [formGroup]="form" id="reject-form" (ngSubmit)="submit()">
        <mat-form-field appearance="outline" class="full">
          <mat-label>Reason</mat-label>
          <textarea
            matInput
            rows="3"
            maxlength="300"
            formControlName="reason"
            placeholder="e.g. no supplier has this part, use an analog"
            cdkFocusInitial
          ></textarea>
          @if (form.controls.reason.hasError('required')) {
            <mat-error>The mechanic needs to know why</mat-error>
          }
        </mat-form-field>
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" mat-dialog-close>Back</button>
      <button mat-flat-button type="submit" form="reject-form" class="danger">Reject</button>
    </mat-dialog-actions>
  `,
  styles: `
    .intro {
      margin: 0 0 12px;
      font-size: 13px;
    }

    .full {
      width: 100%;
    }

    .danger {
      --mat-button-filled-container-color: var(--app-danger);
      --mat-button-filled-label-text-color: #fff;
    }
  `,
})
export class RejectRequestDialog {
  protected readonly data = inject<PartRequest>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<RejectRequestDialog, string>);

  protected readonly form = inject(NonNullableFormBuilder).group({
    reason: ['', [Validators.required, Validators.maxLength(300)]],
  });

  protected submit(): void {
    const reason = this.form.controls.reason.value.trim();
    if (!reason) {
      this.form.markAllAsTouched();
      return;
    }
    this.ref.close(reason);
  }
}
