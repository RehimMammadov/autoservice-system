import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormArray,
  FormControl,
  FormGroup,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';
import {
  EMPTY,
  catchError,
  debounceTime,
  distinctUntilChanged,
  filter,
  finalize,
  map,
  of,
  switchMap,
  tap,
} from 'rxjs';
import {
  Car,
  CarHistory,
  Client,
  CreateVisitRequest,
  CarMaintenance,
  FUEL_TYPES,
  FuelType,
  MAINTENANCE_ITEMS,
  MaintenanceItemCode,
  MaintenanceRecord,
  OIL_INTERVALS,
  PartCategory,
  ServiceWork,
  ServiceWorkSlot,
  StockPart,
  VisitType,
} from '../../../core/api/models';
import { PartsApi } from '../../../core/api/parts.api';
import { ReceptionApi } from '../../../core/api/reception.api';
import { errorMessage } from '../../../core/http/problem';
import { TextCaseDirective, VolumeInputDirective } from '../../../core/ui/input-format';
import { humanize } from '../../../core/ui/labels';
import { Notifier } from '../../../core/ui/notifier';
import { maintenanceView } from '../car-history/maintenance-plan';

const PLATE = /^[A-Za-z0-9-]{4,12}$/;
const VIN = /^[A-HJ-NPR-Za-hj-npr-z0-9]{17}$/;
const PHONE = /^\+?[0-9]{7,15}$/;

export function plateChanges(plate: string, vin: string, plateCar: Car | null, vinCar: Car | null): string[] {
  if (!VIN.test(vin)) {
    return [];
  }
  const notes: string[] = [];
  if (plateCar && plateCar.vin !== vin) {
    const name = `${plateCar.brand} ${plateCar.model}`;
    notes.push(
      `Plate ${plate} is now on ${name} (VIN ${plateCar.vin}). It moves to this car, the ${name} keeps its history without a plate.`,
    );
  }
  if (vinCar && vinCar.vin === vin && vinCar.plateNumber !== plate) {
    const current = vinCar.plateNumber ? `plate ${vinCar.plateNumber}` : 'no plate';
    notes.push(
      `This VIN is ${vinCar.brand} ${vinCar.model} with ${current}. The plate changes to ${plate}, all its history is kept.`,
    );
  }
  return notes;
}
const DEFAULT_OIL_INTERVAL = 10000;

export function lastDoneRecords(
  values: Partial<Record<MaintenanceItemCode, number | null>>,
  allowed: MaintenanceItemCode[],
): MaintenanceRecord[] {
  return allowed
    .map((item) => ({ item, mileage: values[item] ?? null }))
    .filter((record) => record.mileage !== null);
}

const HOME_COUNTRY_CODE = '+994';
const NO_BRAND = 'No brand';

type Lookup =
  | { state: 'idle' }
  | { state: 'searching' }
  | { state: 'new' }
  | { state: 'known'; history: CarHistory; owner: Client | null };

type SlotGroup = FormGroup<{
  category: FormControl<PartCategory>;
  label: FormControl<string>;
  optional: FormControl<boolean>;
  included: FormControl<boolean>;
  brand: FormControl<string>;
  partNumber: FormControl<string>;
  quantity: FormControl<number>;
}>;

type WorkGroup = FormGroup<{
  code: FormControl<string>;
  slots: FormArray<SlotGroup>;
}>;

export function normalizePhone(value: string): string {
  const compact = value.replace(/[\s()-]/g, '');
  if (!compact || compact.startsWith('+')) {
    return compact;
  }
  return HOME_COUNTRY_CODE + compact.replace(/^0+/, '');
}

export function brandOf(part: StockPart): string {
  return part.brand?.trim() || NO_BRAND;
}

const atLeastOne = (control: AbstractControl): ValidationErrors | null =>
  (control as FormArray).length > 0 ? null : { required: true };

@Component({
  selector: 'app-arrival',
  imports: [
    DecimalPipe,
    ReactiveFormsModule,
    RouterLink,
    MatButtonModule,
    MatButtonToggleModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressBarModule,
    MatSelectModule,
    TextCaseDirective,
    VolumeInputDirective,
  ],
  templateUrl: './arrival.html',
  styleUrl: './arrival.scss',
})
export class ArrivalPage {
  private readonly api = inject(ReceptionApi);
  private readonly partsApi = inject(PartsApi);
  private readonly notifier = inject(Notifier);
  private readonly router = inject(Router);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly fuelTypes = FUEL_TYPES;
  protected readonly humanize = humanize;
  protected readonly saving = signal(false);
  protected readonly submitted = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly lookup = signal<Lookup>({ state: 'idle' });
  protected readonly products = signal<Partial<Record<PartCategory, StockPart[]>>>({});
  protected readonly selection = signal<string[]>([]);

  protected readonly catalog = toSignal(
    this.api.serviceWorks().pipe(catchError(() => of<ServiceWork[]>([]))),
    { initialValue: [] as ServiceWork[] },
  );

  protected readonly plateHint = computed(() => {
    switch (this.lookup().state) {
      case 'searching':
        return 'Looking up the car...';
      case 'new':
        return 'New car';
      default:
        return null;
    }
  });
  protected readonly lastMileage = computed(() => {
    const current = this.lookup();
    return this.sameCar()?.mileage ?? null;
  });

  protected readonly form = this.fb.group({
    car: this.fb.group({
      plateNumber: ['', [Validators.required, Validators.pattern(PLATE)]],
      vin: ['', [Validators.required, Validators.pattern(VIN)]],
      brand: ['', [Validators.required, Validators.maxLength(50)]],
      model: ['', [Validators.required, Validators.maxLength(50)]],
      manufactureYear: this.fb.control<number | null>(null, [Validators.min(1950), Validators.max(2100)]),
      mileage: this.fb.control<number | null>(null, [Validators.required, Validators.min(0)]),
      fuelType: this.fb.control<FuelType>('PETROL', Validators.required),
      engineVolume: this.fb.control<number | null>(null, [
        Validators.required,
        Validators.min(0.6),
        Validators.max(8),
      ]),
      enginePower: this.fb.control<number | null>(null, [
        Validators.required,
        Validators.min(40),
        Validators.max(1500),
      ]),
      oilIntervalKm: this.fb.control<number>(DEFAULT_OIL_INTERVAL),
    }),
    lastDone: this.fb.group(
      Object.fromEntries(
        MAINTENANCE_ITEMS.map((item) => [item.code, this.fb.control<number | null>(null, Validators.min(0))]),
      ) as Record<MaintenanceItemCode, FormControl<number | null>>,
    ),
    client: this.fb.group({
      fullName: ['', [Validators.required, Validators.maxLength(100)]],
      phone: ['', [Validators.required, Validators.pattern(PHONE)]],
      email: ['', [Validators.email, Validators.maxLength(100)]],
    }),
    visitType: this.fb.control<VisitType>('REPAIR'),
    complaint: ['', [Validators.required, Validators.maxLength(500)]],
    works: this.fb.array<WorkGroup>([], atLeastOne),
  });

  protected readonly oilIntervals = OIL_INTERVALS;
  protected readonly lastDone = this.form.controls.lastDone.controls;
  protected readonly car = this.form.controls.car.controls;
  protected readonly client = this.form.controls.client.controls;
  protected readonly works = this.form.controls.works;
  protected readonly visitType = toSignal(this.form.controls.visitType.valueChanges, {
    initialValue: 'REPAIR' as VisitType,
  });

  private readonly plateValue = toSignal(
    this.form.controls.car.controls.plateNumber.valueChanges.pipe(map((value) => value.trim().toUpperCase())),
    { initialValue: '' },
  );

  private readonly vinValue = toSignal(
    this.form.controls.car.controls.vin.valueChanges.pipe(
      map((value) => value.trim().toUpperCase()),
      debounceTime(400),
      distinctUntilChanged(),
    ),
    { initialValue: '' },
  );

  private readonly vinCar = toSignal(
    toObservable(this.vinValue).pipe(
      switchMap((vin) =>
        VIN.test(vin) ? this.api.carByVin(vin).pipe(catchError(() => of<Car | null>(null))) : of<Car | null>(null),
      ),
    ),
    { initialValue: null },
  );

  private readonly plateCar = computed(() => {
    const lookup = this.lookup();
    return lookup.state === 'known' ? lookup.history.car : null;
  });

  protected readonly plateNotes = computed(() =>
    plateChanges(this.plateValue(), this.vinValue(), this.plateCar(), this.vinCar()),
  );

  private readonly sameCar = computed(() => {
    const vin = this.vinValue();
    const plateCar = this.plateCar();
    const vinCar = this.vinCar();
    if (plateCar && plateCar.vin === vin) {
      return plateCar;
    }
    return vinCar && vinCar.vin === vin ? vinCar : null;
  });

  private readonly mileageValue = toSignal(
    this.form.controls.car.controls.mileage.valueChanges.pipe(debounceTime(400), distinctUntilChanged()),
    { initialValue: null },
  );

  private readonly fuelValue = toSignal(this.form.controls.car.controls.fuelType.valueChanges, {
    initialValue: 'PETROL' as FuelType,
  });

  private readonly maintenanceQuery = computed(() => {
    const car = this.sameCar();
    return car ? { key: car.plateNumber ?? car.vin, mileage: this.mileageValue() } : null;
  });

  protected readonly maintenance = toSignal(
    toObservable(this.maintenanceQuery).pipe(
      distinctUntilChanged((a, b) => a?.key === b?.key && a?.mileage === b?.mileage),
      switchMap((query) =>
        query
          ? this.api
              .carMaintenance(query.key, query.mileage)
              .pipe(catchError(() => of<CarMaintenance | null>(null)))
          : of<CarMaintenance | null>(null),
      ),
    ),
    { initialValue: null },
  );

  protected readonly maintenanceSuggestions = computed(() => {
    this.formValue();
    const catalog = new Map(this.catalog().map((work) => [work.code, work]));
    return (this.maintenance()?.items ?? [])
      .filter((item) => item.status !== 'OK')
      .map((item) => ({
        item,
        view: maintenanceView(item.status),
        work: catalog.get(item.workCode) ?? null,
        ordered: this.visitType() === 'SERVICE' && this.isSelected(item.workCode),
      }));
  });

  protected readonly lastDoneItems = computed(() => {
    const plan = this.maintenance();
    if (this.sameCar()) {
      const unknown = new Set((plan?.items ?? []).filter((item) => item.status === 'NO_DATA').map((item) => item.item));
      return MAINTENANCE_ITEMS.filter((item) => unknown.has(item.code));
    }
    const electric = this.fuelValue() === 'ELECTRIC';
    return MAINTENANCE_ITEMS.filter((item) => !(electric && item.combustionOnly));
  });

  private readonly formValue = toSignal(this.form.valueChanges, { initialValue: this.form.getRawValue() });

  protected readonly summary = computed(() => {
    this.formValue();
    const catalog = new Map(this.catalog().map((work) => [work.code, work]));
    let hours = 0;
    let parts = 0;
    for (const group of this.works.controls) {
      hours += Number(catalog.get(group.controls.code.value)?.laborHours ?? 0);
      for (const slot of group.controls.slots.controls) {
        if (!slot.controls.included.value) {
          continue;
        }
        const product = this.product(slot.controls.category.value, slot.controls.partNumber.value);
        parts += product ? Number(product.price) * slot.controls.quantity.value : 0;
      }
    }
    return { count: this.works.length, hours, parts };
  });

  constructor() {
    effect(() => {
      const known = this.sameCar();
      this.car.mileage.setValidators([Validators.required, Validators.min(known?.mileage ?? 0)]);
      this.car.mileage.updateValueAndValidity();
    });

    this.works.disable();

    this.form.controls.visitType.valueChanges.pipe(takeUntilDestroyed()).subscribe((type) => {
      const complaint = this.form.controls.complaint;
      if (type === 'SERVICE') {
        complaint.setValidators(Validators.maxLength(500));
        this.works.enable();
      } else {
        complaint.setValidators([Validators.required, Validators.maxLength(500)]);
        this.works.disable();
      }
      complaint.updateValueAndValidity();
    });

    this.client.phone.valueChanges.pipe(takeUntilDestroyed()).subscribe((value) => {
      const normalized = normalizePhone(value);
      if (normalized !== value) {
        this.client.phone.setValue(normalized, { emitEvent: false });
      }
    });

    this.car.fuelType.valueChanges.pipe(takeUntilDestroyed()).subscribe((fuel) => {
      const volume = this.car.engineVolume;
      if (fuel === 'ELECTRIC') {
        volume.setValue(null);
        volume.disable();
      } else {
        volume.enable();
      }
    });

    this.car.plateNumber.valueChanges
      .pipe(
        map((value) => value.trim().toUpperCase()),
        debounceTime(400),
        distinctUntilChanged(),
        tap((plate) => this.lookup.set(PLATE.test(plate) ? { state: 'searching' } : { state: 'idle' })),
        filter((plate) => PLATE.test(plate)),
        switchMap((plate) =>
          this.api.carHistory(plate).pipe(
            switchMap((history) =>
              this.api.client(history.car.ownerId).pipe(
                catchError(() => of(null)),
                map((owner) => ({ history, owner })),
              ),
            ),
            catchError(() => {
              this.lookup.set({ state: 'new' });
              return EMPTY;
            }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe(({ history, owner }) => {
        this.lookup.set({ state: 'known', history, owner });
        this.prefill(history, owner);
      });
  }

  protected isSelected(code: string): boolean {
    return this.selection().includes(code);
  }

  protected workGroup(code: string): WorkGroup | undefined {
    return this.works.controls.find((group) => group.controls.code.value === code);
  }

  protected toggleWork(work: ServiceWork, checked: boolean): void {
    if (checked) {
      this.works.push(
        this.fb.group({
          code: this.fb.control(work.code),
          slots: this.fb.array(work.parts.map((slot) => this.slotGroup(slot))),
        }),
      );
      work.parts.forEach((slot) => this.loadProducts(slot.category));
      this.selection.update((codes) => [...codes, work.code]);
    } else {
      const index = this.works.controls.findIndex((group) => group.controls.code.value === work.code);
      if (index >= 0) {
        this.works.removeAt(index);
      }
      this.selection.update((codes) => codes.filter((code) => code !== work.code));
    }
  }

  protected addToOrder(work: ServiceWork): void {
    if (this.form.controls.visitType.value !== 'SERVICE') {
      this.form.controls.visitType.setValue('SERVICE');
    }
    if (!this.isSelected(work.code)) {
      this.toggleWork(work, true);
    }
  }

  protected brands(category: PartCategory): string[] {
    const list = this.products()[category] ?? [];
    return [...new Set(list.map(brandOf))].sort((a, b) => a.localeCompare(b));
  }

  protected productsOf(category: PartCategory, brand: string): StockPart[] {
    return (this.products()[category] ?? []).filter((part) => brandOf(part) === brand);
  }

  protected product(category: PartCategory, partNumber: string): StockPart | undefined {
    return (this.products()[category] ?? []).find((part) => part.partNumber === partNumber);
  }

  protected loaded(category: PartCategory): boolean {
    return this.products()[category] !== undefined;
  }

  protected brandChanged(slot: SlotGroup): void {
    const options = this.productsOf(slot.controls.category.value, slot.controls.brand.value);
    slot.controls.partNumber.setValue(options.length === 1 ? options[0].partNumber : '');
  }

  protected submit(): void {
    this.submitted.set(true);
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    const service = value.visitType === 'SERVICE';
    const request: CreateVisitRequest = {
      client: {
        fullName: value.client.fullName.trim(),
        phone: value.client.phone.trim(),
        email: value.client.email.trim() || null,
      },
      car: {
        plateNumber: value.car.plateNumber.trim().toUpperCase(),
        vin: value.car.vin.trim().toUpperCase(),
        brand: value.car.brand.trim(),
        model: value.car.model.trim(),
        manufactureYear: value.car.manufactureYear,
        mileage: value.car.mileage ?? 0,
        fuelType: value.car.fuelType,
        engineVolume: value.car.fuelType === 'ELECTRIC' ? null : value.car.engineVolume,
        enginePower: value.car.enginePower ?? 0,
        oilIntervalKm: value.car.oilIntervalKm,
        lastDone: lastDoneRecords(
          value.lastDone,
          this.lastDoneItems().map((item) => item.code),
        ),
      },
      visitType: value.visitType,
      complaint: value.complaint.trim() || null,
      works: service
        ? this.works.controls.map((group) => ({
            code: group.controls.code.value,
            parts: group.controls.slots.controls
              .filter((slot) => slot.controls.included.value)
              .map((slot) => ({
                category: slot.controls.category.value,
                partNumber: slot.controls.partNumber.value,
                partName:
                  this.product(slot.controls.category.value, slot.controls.partNumber.value)?.name ??
                  slot.controls.partNumber.value,
                quantity: slot.controls.quantity.value,
              })),
          }))
        : [],
    };
    this.saving.set(true);
    this.error.set(null);
    this.api
      .registerArrival(request)
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (visit) => {
          const place = visit.bayName
            ? `assigned to ${visit.bayName}`
            : `waiting in queue #${visit.queuePosition}`;
          this.notifier.success(`Visit #${visit.id}: ${visit.plateNumber} ${place}`);
          void this.router.navigate(['/reception/visits']);
        },
        error: (error: HttpErrorResponse) => this.error.set(errorMessage(error)),
      });
  }

  protected includeChanged(slot: SlotGroup, included: boolean): void {
    const { brand, partNumber } = slot.controls;
    slot.controls.included.setValue(included);
    for (const control of [brand, partNumber]) {
      control.setValidators(included ? Validators.required : null);
      control.updateValueAndValidity();
    }
  }

  private slotGroup(slot: ServiceWorkSlot): SlotGroup {
    return this.fb.group({
      category: this.fb.control(slot.category),
      label: this.fb.control(slot.label),
      optional: this.fb.control(slot.optional),
      included: this.fb.control(true),
      brand: this.fb.control('', Validators.required),
      partNumber: this.fb.control('', Validators.required),
      quantity: this.fb.control(slot.quantity, [Validators.required, Validators.min(1), Validators.max(20)]),
    });
  }

  private loadProducts(category: PartCategory): void {
    if (this.loaded(category)) {
      return;
    }
    this.partsApi
      .byCategory(category)
      .pipe(catchError(() => of<StockPart[]>([])))
      .subscribe((parts) => this.products.update((current) => ({ ...current, [category]: parts })));
  }

  private prefill(history: CarHistory, owner: Client | null): void {
    const car = history.car;
    this.form.controls.car.patchValue({
      vin: car.vin,
      brand: car.brand,
      model: car.model,
      manufactureYear: car.manufactureYear,
      fuelType: car.fuelType,
      engineVolume: car.engineVolume,
      enginePower: car.enginePower,
      oilIntervalKm: car.oilIntervalKm,
    });
    if (owner) {
      this.form.controls.client.patchValue({
        fullName: owner.fullName,
        phone: owner.phone,
        email: owner.email ?? '',
      });
    }
  }
}
