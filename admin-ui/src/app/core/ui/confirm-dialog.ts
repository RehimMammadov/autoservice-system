import { Component, inject } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Observable } from 'rxjs';

export interface ConfirmOptions {
  title: string;
  message: string;
  confirmLabel: string;
  danger?: boolean;
  reasonLabel?: string;
}

export interface ConfirmResult {
  reason: string;
}

@Component({
  selector: 'app-confirm-dialog',
  imports: [ReactiveFormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>{{ data.title }}</h2>
    <mat-dialog-content>
      <p class="message">{{ data.message }}</p>
      @if (data.reasonLabel) {
        <mat-form-field appearance="outline" class="reason">
          <mat-label>{{ data.reasonLabel }}</mat-label>
          <textarea matInput rows="3" maxlength="300" [formControl]="reason" cdkFocusInitial></textarea>
          @if (reason.hasError('required')) {
            <mat-error>Please enter a reason</mat-error>
          }
        </mat-form-field>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" mat-dialog-close>Back</button>
      <button mat-flat-button type="button" [class.danger]="data.danger" (click)="confirm()">
        {{ data.confirmLabel }}
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .message {
      margin: 0 0 12px;
      color: var(--app-text-muted);
      white-space: pre-line;
    }

    .reason {
      width: 100%;
    }

    .danger {
      --mat-button-filled-container-color: var(--app-danger);
    }
  `,
})
export class ConfirmDialog {
  protected readonly data = inject<ConfirmOptions>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<ConfirmDialog, ConfirmResult>);

  protected readonly reason = inject(NonNullableFormBuilder).control(
    '',
    this.data.reasonLabel ? [Validators.required, Validators.maxLength(300)] : [],
  );

  protected confirm(): void {
    if (this.reason.invalid) {
      this.reason.markAsTouched();
      return;
    }
    this.ref.close({ reason: this.reason.value.trim() });
  }
}

export function confirmAction(dialog: MatDialog, options: ConfirmOptions): Observable<ConfirmResult | undefined> {
  return dialog
    .open<ConfirmDialog, ConfirmOptions, ConfirmResult>(ConfirmDialog, {
      data: options,
      width: '440px',
      maxWidth: 'calc(100vw - 32px)',
      autoFocus: options.reasonLabel ? 'first-tabbable' : 'dialog',
    })
    .afterClosed();
}
