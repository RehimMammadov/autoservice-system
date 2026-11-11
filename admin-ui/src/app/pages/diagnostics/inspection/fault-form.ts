import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, output, signal, viewChild } from '@angular/core';
import {
  FormArray,
  FormControl,
  FormGroup,
  FormGroupDirective,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { finalize } from 'rxjs';
import { DiagnosticsApi } from '../../../core/api/diagnostics.api';
import {
  CatalogPart,
  FAULT_PRIORITIES,
  Fault,
  FaultPriority,
  SPECIALIZATIONS,
  Specialization,
} from '../../../core/api/models';
import { errorMessage } from '../../../core/http/problem';
import { humanize } from '../../../core/ui/labels';

type PartGroup = FormGroup<{ partNumber: FormControl<string>; quantity: FormControl<number> }>;

@Component({
  selector: 'app-fault-form',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
  ],
  template: `
    <form [formGroup]="form" (ngSubmit)="submit()">
      @if (error(); as message) {
        <p class="notice-error" role="alert"><mat-icon>error</mat-icon>{{ message }}</p>
      }
      <div class="form-grid">
        <mat-form-field appearance="outline" class="span-2">
          <mat-label>Fault</mat-label>
          <input matInput formControlName="title" placeholder="e.g. Brake pads worn" />
          @if (form.controls.title.hasError('required')) {
            <mat-error>Title is required</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Category</mat-label>
          <mat-select formControlName="category">
            @for (category of categories; track category) {
              <mat-option [value]="category">{{ humanize(category) }}</mat-option>
            }
          </mat-select>
          <mat-hint>A mechanic of this specialization is assigned</mat-hint>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Priority</mat-label>
          <mat-select formControlName="priority">
            @for (priority of priorities; track priority) {
              <mat-option [value]="priority">{{ humanize(priority) }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Labor, hours</mat-label>
          <input matInput type="number" step="0.25" formControlName="laborHours" />
          @if (form.controls.laborHours.invalid) {
            <mat-error>0.25 - 99.99</mat-error>
          }
        </mat-form-field>
        <mat-form-field appearance="outline" class="span-all">
          <mat-label>Description (optional)</mat-label>
          <textarea matInput rows="2" formControlName="description" maxlength="1000"></textarea>
        </mat-form-field>
      </div>

      <div class="parts">
        <div class="parts-head">
          <span class="section-title">Parts</span>
          <button mat-stroked-button type="button" (click)="addPart()" [disabled]="parts.length >= 20">
            <mat-icon>add</mat-icon>
            Add part
          </button>
        </div>
        @for (part of parts.controls; track part; let index = $index) {
          <div class="part-row" [formGroup]="part">
            <mat-form-field appearance="outline" class="part-select">
              <mat-label>Part</mat-label>
              <mat-select formControlName="partNumber">
                @for (item of catalog(); track item.id) {
                  <mat-option [value]="item.partNumber">
                    {{ item.partNumber }} · {{ item.name }} ({{ item.availableQuantity }} available)
                  </mat-option>
                }
              </mat-select>
              @if (part.controls.partNumber.hasError('required')) {
                <mat-error>Choose a part</mat-error>
              }
            </mat-form-field>
            <mat-form-field appearance="outline" class="qty">
              <mat-label>Qty</mat-label>
              <input matInput type="number" min="1" max="100" formControlName="quantity" />
            </mat-form-field>
            <button mat-icon-button type="button" (click)="removePart(index)" [attr.aria-label]="'Remove part ' + (index + 1)">
              <mat-icon>delete</mat-icon>
            </button>
          </div>
        } @empty {
          <p class="muted no-parts">No parts needed for this fault</p>
        }
      </div>

      <div class="form-actions">
        <button mat-flat-button type="submit" [disabled]="saving()">
          <mat-icon>add</mat-icon>
          Add fault
        </button>
      </div>
    </form>
  `,
  styles: `
    .form-grid {
      grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
    }

    .span-2 {
      grid-column: span 2;
    }

    .parts {
      margin-top: 4px;
    }

    .parts-head {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 8px;
    }

    .part-row {
      display: flex;
      align-items: flex-start;
      gap: 12px;
    }

    .part-select {
      flex: 1;
      min-width: 0;
    }

    .qty {
      width: 96px;
    }

    .part-row button {
      margin-top: 4px;
    }

    .no-parts {
      margin: 0 0 8px;
    }

    .notice-error {
      display: flex;
      align-items: center;
      gap: 8px;
      margin: 0 0 16px;
      padding: 10px 12px;
      border-radius: var(--app-radius-sm);
      background: var(--app-danger-soft);
      color: var(--app-danger);
    }

    @media (max-width: 600px) {
      .span-2 {
        grid-column: auto;
      }
    }
  `,
})
export class FaultForm {
  private readonly api = inject(DiagnosticsApi);
  private readonly fb = inject(NonNullableFormBuilder);

  readonly inspectionId = input.required<number>();
  readonly catalog = input<CatalogPart[]>([]);
  readonly added = output<Fault>();

  protected readonly categories = SPECIALIZATIONS;
  protected readonly priorities = FAULT_PRIORITIES;
  protected readonly humanize = humanize;
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  private readonly formDirective = viewChild.required(FormGroupDirective);

  protected readonly form = this.fb.group({
    title: ['', [Validators.required, Validators.maxLength(150)]],
    description: ['', Validators.maxLength(1000)],
    category: this.fb.control<Specialization>('SUSPENSION', Validators.required),
    priority: this.fb.control<FaultPriority>('RECOMMENDED', Validators.required),
    laborHours: this.fb.control<number | null>(1, [
      Validators.required,
      Validators.min(0.25),
      Validators.max(99.99),
    ]),
    parts: this.fb.array([] as PartGroup[]),
  });

  protected get parts(): FormArray<PartGroup> {
    return this.form.controls.parts;
  }

  protected addPart(): void {
    this.parts.push(this.partGroup());
  }

  protected removePart(index: number): void {
    this.parts.removeAt(index);
  }

  protected submit(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    const names = new Map(this.catalog().map((part) => [part.partNumber, part.name]));
    this.saving.set(true);
    this.error.set(null);
    this.api
      .addFault(this.inspectionId(), {
        title: value.title.trim(),
        description: value.description.trim() || null,
        category: value.category,
        priority: value.priority,
        laborHours: value.laborHours ?? 1,
        parts: value.parts.map((part) => ({
          partNumber: part.partNumber,
          partName: names.get(part.partNumber) ?? part.partNumber,
          quantity: part.quantity,
        })),
      })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (fault) => {
          this.parts.clear();
          this.formDirective().resetForm({
            title: '',
            description: '',
            category: value.category,
            priority: 'RECOMMENDED',
            laborHours: 1,
          });
          this.added.emit(fault);
        },
        error: (error: HttpErrorResponse) => this.error.set(errorMessage(error)),
      });
  }

  private partGroup(): PartGroup {
    return this.fb.group({
      partNumber: ['', Validators.required],
      quantity: [1, [Validators.required, Validators.min(1), Validators.max(100)]],
    });
  }
}
