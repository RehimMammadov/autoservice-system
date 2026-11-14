import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, output, signal, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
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
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { catchError, finalize, of, startWith } from 'rxjs';
import { DiagnosticsApi } from '../../../core/api/diagnostics.api';
import {
  CatalogPart,
  FAULT_PRIORITIES,
  Fault,
  FaultPriority,
  PartCategory,
  PartGroup,
  PartGroupInfo,
  Specialization,
} from '../../../core/api/models';
import { PartsApi } from '../../../core/api/parts.api';
import { errorMessage } from '../../../core/http/problem';
import { humanize } from '../../../core/ui/labels';

type PartRow = FormGroup<{ partNumber: FormControl<string>; quantity: FormControl<number> }>;

export type PartScope = 'category' | 'group' | 'all';

export const DEFAULT_FAULT_GROUP: PartGroup = 'SUSPENSION_STEERING';

const GROUP_SPECIALIZATION: Record<string, Specialization> = {
  ENGINE: 'ENGINE',
  FILTERS: 'ENGINE',
  BRAKES: 'SUSPENSION',
  SUSPENSION_STEERING: 'SUSPENSION',
  TRANSMISSION_DRIVETRAIN: 'ENGINE',
  ELECTRICAL: 'ELECTRICAL',
  COOLING: 'ENGINE',
  FUEL: 'ENGINE',
  EXHAUST: 'ENGINE',
  HEATING_AC: 'ELECTRICAL',
  LIGHTING: 'ELECTRICAL',
  BODY: 'BODY',
  WHEELS_TIRES: 'SUSPENSION',
  OILS_FLUIDS: 'ENGINE',
  OTHER: 'BODY',
};

export function specializationOf(group: PartGroup): Specialization {
  return GROUP_SPECIALIZATION[group] ?? 'BODY';
}

export function partsInScope(
  catalog: CatalogPart[],
  scope: PartScope,
  group: PartGroup | null,
  category: PartCategory | null,
  search: string,
): CatalogPart[] {
  const query = search.trim().toLowerCase();
  return catalog.filter(
    (part) =>
      (scope === 'all' ||
        (scope === 'group' && part.group === group) ||
        (scope === 'category' && (category ? part.category === category : part.group === group))) &&
      (!query ||
        part.name.toLowerCase().includes(query) ||
        part.partNumber.toLowerCase().includes(query) ||
        (part.brand ?? '').toLowerCase().includes(query)),
  );
}

@Component({
  selector: 'app-fault-form',
  imports: [
    ReactiveFormsModule,
    MatButtonModule,
    MatButtonToggleModule,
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
          <mat-select formControlName="partGroup" (selectionChange)="groupChanged()">
            @for (group of groups(); track group.group) {
              <mat-option [value]="group.group">{{ group.label }}</mat-option>
            }
          </mat-select>
          <mat-hint>Mechanic: {{ humanize(specialization()) }}</mat-hint>
        </mat-form-field>
        <mat-form-field appearance="outline">
          <mat-label>Subcategory</mat-label>
          <mat-select formControlName="partCategory">
            <mat-option [value]="null">Not specified</mat-option>
            @for (category of subcategories(); track category.code) {
              <mat-option [value]="category.code">{{ category.label }}</mat-option>
            }
          </mat-select>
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
        @if (parts.length > 0) {
          <div class="parts-filter">
            <mat-button-toggle-group
              [value]="scope()"
              (change)="scope.set($event.value)"
              aria-label="Which parts to show"
              hideSingleSelectionIndicator
            >
              <mat-button-toggle value="category">{{ categoryLabel() ?? groupLabel() }}</mat-button-toggle>
              @if (categoryLabel()) {
                <mat-button-toggle value="group">{{ groupLabel() }}</mat-button-toggle>
              }
              <mat-button-toggle value="all">All parts</mat-button-toggle>
            </mat-button-toggle-group>
            <label class="search">
              <mat-icon>search</mat-icon>
              <input
                type="search"
                placeholder="Name, number or brand..."
                aria-label="Search parts"
                [value]="search()"
                (input)="search.set($any($event.target).value)"
              />
            </label>
            <span class="muted count">{{ visibleParts().length }} part(s)</span>
          </div>
        }
        @for (part of parts.controls; track part; let index = $index) {
          <div class="part-row" [formGroup]="part">
            <mat-form-field appearance="outline" class="part-select">
              <mat-label>Part</mat-label>
              <mat-select formControlName="partNumber">
                @for (item of optionsFor(part.controls.partNumber.value); track item.id) {
                  <mat-option [value]="item.partNumber">
                    <span class="option">
                      <span>{{ item.name }}</span>
                      <small [class.out]="item.availableQuantity === 0">
                        {{ item.partNumber }} · {{ item.categoryLabel }} ·
                        {{ item.availableQuantity > 0 ? item.availableQuantity + ' available' : 'out of stock' }}
                      </small>
                    </span>
                  </mat-option>
                } @empty {
                  <mat-option disabled>No parts in this category, choose "All parts"</mat-option>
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

    .parts-filter {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 12px;
      margin-bottom: 12px;

      .search {
        flex: 1;
        min-width: 200px;
        max-width: 360px;
      }

      .count {
        font-size: 12px;
      }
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
  private readonly partsApi = inject(PartsApi);
  private readonly fb = inject(NonNullableFormBuilder);

  readonly inspectionId = input.required<number>();
  readonly catalog = input<CatalogPart[]>([]);
  readonly added = output<Fault>();

  protected readonly priorities = FAULT_PRIORITIES;
  protected readonly humanize = humanize;
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly scope = signal<PartScope>('category');
  protected readonly search = signal('');
  private readonly formDirective = viewChild.required(FormGroupDirective);

  protected readonly groups = toSignal(
    this.partsApi.categories().pipe(catchError(() => of<PartGroupInfo[]>([]))),
    { initialValue: [] as PartGroupInfo[] },
  );

  protected readonly form = this.fb.group({
    title: ['', [Validators.required, Validators.maxLength(150)]],
    description: ['', Validators.maxLength(1000)],
    partGroup: this.fb.control<PartGroup>(DEFAULT_FAULT_GROUP, Validators.required),
    partCategory: this.fb.control<PartCategory | null>(null),
    priority: this.fb.control<FaultPriority>('RECOMMENDED', Validators.required),
    laborHours: this.fb.control<number | null>(1, [
      Validators.required,
      Validators.min(0.25),
      Validators.max(99.99),
    ]),
    parts: this.fb.array([] as PartRow[]),
  });

  private readonly group = toSignal(
    this.form.controls.partGroup.valueChanges.pipe(startWith(this.form.controls.partGroup.value)),
    { initialValue: DEFAULT_FAULT_GROUP },
  );

  private readonly category = toSignal(
    this.form.controls.partCategory.valueChanges.pipe(startWith(this.form.controls.partCategory.value)),
    { initialValue: null },
  );

  protected readonly specialization = computed(() => specializationOf(this.group()));

  protected readonly subcategories = computed(
    () => this.groups().find((group) => group.group === this.group())?.categories ?? [],
  );

  protected readonly groupLabel = computed(
    () => this.groups().find((group) => group.group === this.group())?.label ?? humanize(this.group()),
  );

  protected readonly categoryLabel = computed(() => {
    const code = this.category();
    return code ? (this.subcategories().find((category) => category.code === code)?.label ?? null) : null;
  });

  protected readonly visibleParts = computed(() =>
    partsInScope(this.catalog(), this.scope(), this.group(), this.category(), this.search()),
  );

  protected get parts(): FormArray<PartRow> {
    return this.form.controls.parts;
  }

  protected optionsFor(selected: string): CatalogPart[] {
    const visible = this.visibleParts();
    if (!selected || visible.some((part) => part.partNumber === selected)) {
      return visible;
    }
    const chosen = this.catalog().find((part) => part.partNumber === selected);
    return chosen ? [chosen, ...visible] : visible;
  }

  protected groupChanged(): void {
    this.form.controls.partCategory.setValue(null);
    this.scope.set('category');
  }

  protected addPart(): void {
    this.parts.push(this.partRow());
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
        category: specializationOf(value.partGroup),
        partGroup: value.partGroup,
        partCategory: value.partCategory,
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
          this.search.set('');
          this.formDirective().resetForm({
            title: '',
            description: '',
            partGroup: value.partGroup,
            partCategory: null,
            priority: 'RECOMMENDED',
            laborHours: 1,
          });
          this.added.emit(fault);
        },
        error: (error: HttpErrorResponse) => this.error.set(errorMessage(error)),
      });
  }

  private partRow(): PartRow {
    return this.fb.group({
      partNumber: ['', Validators.required],
      quantity: [1, [Validators.required, Validators.min(1), Validators.max(100)]],
    });
  }
}
