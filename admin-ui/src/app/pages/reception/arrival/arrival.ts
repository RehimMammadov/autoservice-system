import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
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
import { CarHistory, Client, CreateVisitRequest, FUEL_TYPES, FuelType } from '../../../core/api/models';
import { ReceptionApi } from '../../../core/api/reception.api';
import { errorMessage } from '../../../core/http/problem';
import { humanize } from '../../../core/ui/labels';
import { Notifier } from '../../../core/ui/notifier';

const PLATE = /^[A-Za-z0-9-]{4,12}$/;
const VIN = /^[A-HJ-NPR-Za-hj-npr-z0-9]{17}$/;
const PHONE = /^\+?[0-9]{7,15}$/;

type Lookup =
  | { state: 'idle' }
  | { state: 'searching' }
  | { state: 'new' }
  | { state: 'known'; history: CarHistory; owner: Client | null };

@Component({
  selector: 'app-arrival',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressBarModule,
    MatSelectModule,
  ],
  templateUrl: './arrival.html',
  styleUrl: './arrival.scss',
})
export class ArrivalPage {
  private readonly api = inject(ReceptionApi);
  private readonly notifier = inject(Notifier);
  private readonly router = inject(Router);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly fuelTypes = FUEL_TYPES;
  protected readonly humanize = humanize;
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly lookup = signal<Lookup>({ state: 'idle' });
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
    return current.state === 'known' ? current.history.car.mileage : null;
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
    }),
    client: this.fb.group({
      fullName: ['', [Validators.required, Validators.maxLength(100)]],
      phone: ['', [Validators.required, Validators.pattern(PHONE)]],
      email: ['', [Validators.email, Validators.maxLength(100)]],
    }),
    complaint: ['', [Validators.required, Validators.maxLength(500)]],
  });

  protected readonly car = this.form.controls.car.controls;
  protected readonly client = this.form.controls.client.controls;

  constructor() {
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
              this.car.mileage.setValidators([Validators.required, Validators.min(0)]);
              this.car.mileage.updateValueAndValidity();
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

  protected submit(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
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
      },
      complaint: value.complaint.trim(),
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
    });
    this.car.mileage.setValidators([Validators.required, Validators.min(car.mileage)]);
    this.car.mileage.updateValueAndValidity();
    if (owner) {
      this.form.controls.client.patchValue({
        fullName: owner.fullName,
        phone: owner.phone,
        email: owner.email ?? '',
      });
    }
  }
}
