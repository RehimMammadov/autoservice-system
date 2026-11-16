import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { finalize } from 'rxjs';
import { Client } from '../../../core/api/models';
import { ReceptionApi } from '../../../core/api/reception.api';
import { errorMessage } from '../../../core/http/problem';
import { TextCaseDirective } from '../../../core/ui/input-format';
import { normalizePhone } from '../arrival/arrival';

const PHONE = /^\+?[0-9]{7,15}$/;

@Component({
  selector: 'app-edit-client-dialog',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    TextCaseDirective,
  ],
  template: `
    <h2 mat-dialog-title>Edit contact</h2>
    <mat-dialog-content>
      <form [formGroup]="form" id="client-form" class="form" (ngSubmit)="submit()">
        <mat-form-field appearance="outline">
          <mat-label>Full name</mat-label>
          <input matInput formControlName="fullName" appTextCase="title" autocomplete="off" cdkFocusInitial />
          @if (form.controls.fullName.invalid) {
            <mat-error>Name is required, up to 100 characters</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Phone</mat-label>
          <input matInput formControlName="phone" inputmode="tel" autocomplete="off" />
          <mat-icon matSuffix>call</mat-icon>
          @if (form.controls.phone.invalid) {
            <mat-error>7-15 digits, optionally starting with +</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Email</mat-label>
          <input matInput type="email" formControlName="email" autocomplete="off" />
          <mat-icon matSuffix>mail</mat-icon>
          <mat-hint>Notifications are sent to this address</mat-hint>
          @if (form.controls.email.invalid) {
            <mat-error>Enter a valid email</mat-error>
          }
        </mat-form-field>
      </form>
      @if (error(); as message) {
        <p class="error" role="alert">{{ message }}</p>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button type="button" mat-dialog-close>Cancel</button>
      <button mat-flat-button type="submit" form="client-form" [disabled]="saving()">Save</button>
    </mat-dialog-actions>
  `,
  styles: `
    .form {
      display: flex;
      flex-direction: column;
      gap: 4px;
      padding-top: 4px;
    }

    .error {
      margin: 8px 0 0;
      color: var(--app-danger);
    }
  `,
})
export class EditClientDialog {
  protected readonly data = inject<Client>(MAT_DIALOG_DATA);
  private readonly ref = inject(MatDialogRef<EditClientDialog, Client>);
  private readonly api = inject(ReceptionApi);

  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    fullName: [this.data.fullName, [Validators.required, Validators.maxLength(100)]],
    phone: [this.data.phone, [Validators.required, Validators.pattern(PHONE)]],
    email: [this.data.email ?? '', [Validators.email, Validators.maxLength(100)]],
  });

  constructor() {
    this.form.controls.phone.valueChanges.pipe(takeUntilDestroyed()).subscribe((value) => {
      const normalized = normalizePhone(value);
      if (normalized !== value) {
        this.form.controls.phone.setValue(normalized, { emitEvent: false });
      }
    });
  }

  protected submit(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    const email = value.email.trim();
    this.saving.set(true);
    this.error.set(null);
    this.api
      .updateClient(this.data.id, {
        fullName: value.fullName.trim(),
        phone: value.phone.trim(),
        email: email || null,
      })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (client) => this.ref.close(client),
        error: (error: HttpErrorResponse) => this.error.set(errorMessage(error)),
      });
  }
}
