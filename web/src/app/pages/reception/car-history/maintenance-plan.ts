import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, output, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { finalize } from 'rxjs';
import {
  CarMaintenance,
  MaintenanceItem,
  MaintenanceItemCode,
  MaintenanceStatus,
  OIL_INTERVALS,
} from '../../../core/api/models';
import { ReceptionApi } from '../../../core/api/reception.api';
import { errorMessage } from '../../../core/http/problem';
import { Tone } from '../../../core/ui/labels';
import { Notifier } from '../../../core/ui/notifier';

export interface MaintenanceView {
  label: string;
  tone: Tone;
  icon: string;
}

export function maintenanceView(status: MaintenanceStatus): MaintenanceView {
  switch (status) {
    case 'DUE':
      return { label: 'Due', tone: 'danger', icon: 'error' };
    case 'DUE_SOON':
      return { label: 'Due soon', tone: 'warning', icon: 'schedule' };
    case 'NO_DATA':
      return { label: 'No data', tone: 'neutral', icon: 'help' };
    default:
      return { label: 'OK', tone: 'success', icon: 'check_circle' };
  }
}

export function suggestedItems(items: MaintenanceItem[]): MaintenanceItem[] {
  return items.filter((item) => item.status !== 'OK');
}

type RecordsForm = FormGroup<Record<string, FormControl<number | null>>>;

@Component({
  selector: 'app-maintenance-plan',
  imports: [
    DatePipe,
    DecimalPipe,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressSpinnerModule,
    MatSelectModule,
    MatTooltipModule,
    ReactiveFormsModule,
  ],
  template: `
    <section class="card">
      <div class="card-header">
        <div>
          <h2 class="card-title"><mat-icon>event_repeat</mat-icon>Maintenance plan</h2>
          <p class="card-description">
            Counted from the last time every work was done for this car, in the service or recorded at reception.
          </p>
        </div>
        @if (data(); as plan) {
          <div class="head-actions">
            <span class="summary-chip">
              Oil every <strong>{{ plan.oilIntervalKm | number }} km</strong>
            </span>
            @if (plan.dueCount) {
              <span class="badge badge-danger">{{ plan.dueCount }} due</span>
            } @else {
              <span class="badge badge-success">Nothing due</span>
            }
            @if (canEdit() && !editing()) {
              <button mat-stroked-button type="button" (click)="startEdit(plan)">
                <mat-icon>edit</mat-icon>Edit
              </button>
            }
          </div>
        }
      </div>

      @if (error(); as message) {
        <p class="notice notice-error" role="alert"><mat-icon>error</mat-icon>{{ message }}</p>
      }

      @if (data(); as plan) {
        @if (editing()) {
          <form class="edit" [formGroup]="form" (ngSubmit)="save()">
            <mat-form-field appearance="outline" class="interval">
              <mat-label>Engine oil interval</mat-label>
              <mat-select [formControl]="interval">
                @for (km of intervals; track km) {
                  <mat-option [value]="km">{{ km | number }} km</mat-option>
                }
              </mat-select>
            </mat-form-field>
            <p class="muted hint">
              Last done outside the service, km. Empty removes the recorded value, works done in the service
              always count.
            </p>
            <div class="records">
              @for (item of plan.items; track item.item) {
                <mat-form-field appearance="outline">
                  <mat-label>{{ item.title }}</mat-label>
                  <input matInput type="number" min="0" [max]="plan.mileage" [formControlName]="item.item" />
                  <span matTextSuffix>km</span>
                  @if (form.controls[item.item].invalid) {
                    <mat-error>0 - {{ plan.mileage | number }} km</mat-error>
                  }
                </mat-form-field>
              }
            </div>
            <div class="form-actions">
              <button mat-stroked-button type="button" (click)="editing.set(false)">Cancel</button>
              <button mat-flat-button type="submit" [disabled]="saving()">Save</button>
            </div>
          </form>
        }

        <div class="table-wrap">
          <table class="data-table">
            <thead>
              <tr>
                <th>Work</th>
                <th>Status</th>
                <th>Last done</th>
                <th>Next</th>
                <th>Note</th>
              </tr>
            </thead>
            <tbody>
              @for (row of rows(); track row.item.item) {
                <tr>
                  <td><strong>{{ row.item.title }}</strong></td>
                  <td>
                    <span [class]="'badge badge-' + row.view.tone">
                      <mat-icon class="badge-icon">{{ row.view.icon }}</mat-icon>{{ row.view.label }}
                    </span>
                  </td>
                  <td>
                    @if (row.item.lastMileage !== null) {
                      <span class="row-text">
                        <strong>{{ row.item.lastMileage | number }} km</strong>
                        <small>
                          @if (row.item.lastDate) {
                            {{ row.item.lastDate | date: 'dd.MM.yyyy' }} ·
                          }
                          @if (row.item.source === 'RECORDED') {
                            recorded at reception
                          } @else {
                            visit #{{ row.item.lastVisitId }}
                          }
                        </small>
                      </span>
                    } @else {
                      <span class="muted">-</span>
                    }
                  </td>
                  <td>
                    @if (row.item.nextMileage !== null || row.item.nextDate) {
                      <span class="row-text">
                        @if (row.item.nextMileage !== null) {
                          <strong>{{ row.item.nextMileage | number }} km</strong>
                        }
                        @if (row.item.nextDate) {
                          <small>or by {{ row.item.nextDate | date: 'dd.MM.yyyy' }}</small>
                        }
                      </span>
                    } @else {
                      <span class="muted">every {{ row.item.intervalKm | number }} km</span>
                    }
                  </td>
                  <td class="wrap">
                    @if (row.item.reason) {
                      <span>{{ row.item.reason }}</span>
                    }
                    @if (row.item.note) {
                      <small class="muted note">{{ row.item.note }}</small>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>

        @if (plan.reminders.length) {
          <div class="reminders">
            <span class="reminders-title"><mat-icon>mail</mat-icon>Reminders sent</span>
            @for (reminder of plan.reminders; track $index) {
              <span class="reminder" [matTooltip]="'At ' + (reminder.carMileage | number) + ' km'">
                {{ titleOf(reminder.item) }} · {{ label(reminder.status) }} ·
                {{ reminder.sentAt | date: 'dd.MM.yyyy HH:mm' }}
              </span>
            }
          </div>
        }
      } @else if (!error()) {
        <div class="loading"><mat-spinner diameter="28" /></div>
      }
    </section>
  `,
  styles: `
    .head-actions {
      display: flex;
      align-items: center;
      gap: 10px;
      flex-wrap: wrap;
    }

    .badge-icon {
      width: 15px;
      height: 15px;
      font-size: 15px;
      margin-right: 4px;
    }

    .wrap {
      white-space: normal;
      min-width: 220px;
    }

    .note {
      display: block;
    }

    .edit {
      display: flex;
      flex-direction: column;
      gap: 4px;
      margin-bottom: 16px;
      padding: 16px;
      border: 1px solid var(--app-border);
      border-radius: 10px;
    }

    .interval {
      max-width: 260px;
    }

    .hint {
      margin: 0 0 8px;
      font-size: 13px;
    }

    .records {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
      gap: 0 12px;
    }

    .form-actions {
      display: flex;
      justify-content: flex-end;
      gap: 8px;
    }

    .reminders {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 8px;
      margin-top: 14px;
      font-size: 12px;
    }

    .reminders-title {
      display: inline-flex;
      align-items: center;
      gap: 4px;
      font-weight: 600;

      mat-icon {
        width: 16px;
        height: 16px;
        font-size: 16px;
      }
    }

    .reminder {
      padding: 2px 8px;
      border-radius: 999px;
      background: var(--app-neutral-soft);
    }

    .loading {
      display: grid;
      place-items: center;
      min-height: 100px;
    }
  `,
})
export class MaintenancePlan {
  private readonly api = inject(ReceptionApi);
  private readonly notifier = inject(Notifier);

  readonly plate = input.required<string>();
  readonly canEdit = input(false);
  readonly changed = output<CarMaintenance>();

  protected readonly intervals = OIL_INTERVALS;
  protected readonly data = signal<CarMaintenance | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly editing = signal(false);
  protected readonly saving = signal(false);
  protected readonly interval = new FormControl<number>(10000, { nonNullable: true });
  protected form: RecordsForm = new FormGroup({});

  protected readonly rows = computed(() =>
    (this.data()?.items ?? []).map((item) => ({ item, view: maintenanceView(item.status) })),
  );

  constructor() {
    effect(() => this.load(this.plate()));
  }

  protected label(status: MaintenanceStatus): string {
    return maintenanceView(status).label;
  }

  protected titleOf(code: MaintenanceItemCode): string {
    return this.data()?.items.find((item) => item.item === code)?.title ?? code;
  }

  protected startEdit(plan: CarMaintenance): void {
    this.interval.setValue(plan.oilIntervalKm);
    const controls: Record<string, FormControl<number | null>> = {};
    for (const item of plan.items) {
      controls[item.item] = new FormControl<number | null>(
        item.source === 'RECORDED' ? item.lastMileage : null,
        [Validators.min(0), Validators.max(plan.mileage)],
      );
    }
    this.form = new FormGroup(controls);
    this.editing.set(true);
  }

  protected save(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    const plan = this.data();
    if (!plan) {
      return;
    }
    const records = plan.items
      .filter((item) => {
        const value = this.form.controls[item.item].value;
        const recorded = item.source === 'RECORDED' ? item.lastMileage : null;
        return value !== recorded;
      })
      .map((item) => ({ item: item.item, mileage: this.form.controls[item.item].value }));
    this.saving.set(true);
    this.api
      .updateMaintenance(this.plate(), { oilIntervalKm: this.interval.value, records })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (updated) => {
          this.data.set(updated);
          this.editing.set(false);
          this.notifier.success('Maintenance plan updated');
          this.changed.emit(updated);
        },
        error: (error: HttpErrorResponse) => this.error.set(errorMessage(error)),
      });
  }

  private load(plate: string): void {
    this.error.set(null);
    this.data.set(null);
    this.api.carMaintenance(plate).subscribe({
      next: (plan) => {
        this.data.set(plan);
        this.changed.emit(plan);
      },
      error: (error: HttpErrorResponse) => this.error.set(errorMessage(error)),
    });
  }
}
