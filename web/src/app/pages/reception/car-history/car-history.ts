import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, inject, input, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatAutocompleteModule, MatAutocompleteSelectedEvent } from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router, RouterLink } from '@angular/router';
import { catchError, debounceTime, distinctUntilChanged, map, of, startWith, switchMap } from 'rxjs';
import { Car, CarHistory, VisitDetails } from '../../../core/api/models';
import { ReceptionApi } from '../../../core/api/reception.api';
import { Remote } from '../../../core/api/remote';
import { AuthService } from '../../../core/auth/auth.service';
import { avatarColor, humanize, initials, statusView } from '../../../core/ui/labels';
import { MaintenancePlan } from './maintenance-plan';
import { OilBook } from './oil-book';

export const MIN_SEARCH_LENGTH = 2;

@Component({
  selector: 'app-car-history',
  imports: [
    DatePipe,
    DecimalPipe,
    MatAutocompleteModule,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
    MaintenancePlan,
    OilBook,
    RouterLink,
  ],
  templateUrl: './car-history.html',
  styleUrl: './car-history.scss',
})
export class CarHistoryPage {
  private readonly api = inject(ReceptionApi);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthService);

  readonly plate = input<string>();

  protected readonly humanize = humanize;
  protected readonly term = signal('');
  protected readonly canOpenInspection = computed(() => this.auth.hasAnyRole(['ADMIN', 'MECHANIC']));
  protected readonly canEditMaintenance = computed(() => this.auth.hasAnyRole(['ADMIN']));
  protected readonly oilInterval = signal<number | null>(null);
  protected readonly openingPdf = signal(false);

  protected readonly suggestions = toSignal(
    toObservable(this.term).pipe(
      map((value) => value.trim().toUpperCase()),
      debounceTime(300),
      distinctUntilChanged(),
      switchMap((value) =>
        value.length < MIN_SEARCH_LENGTH
          ? of<Car[] | null>(null)
          : this.api.searchCars(value).pipe(
              catchError(() => of<Car[]>([])),
              startWith<Car[] | null>(null),
            ),
      ),
    ),
    { initialValue: null },
  );

  protected readonly history = toSignal(
    toObservable(this.plate).pipe(
      switchMap((plate) =>
        !plate
          ? of(null)
          : this.api.carHistory(plate).pipe(
              map((data): Remote<CarHistory> => ({ state: 'ready', data })),
              catchError(() => of<Remote<CarHistory>>({ state: 'error' })),
              startWith<Remote<CarHistory>>({ state: 'loading' }),
            ),
      ),
    ),
    { initialValue: null },
  );

  protected readonly visits = computed(() => {
    const history = this.history();
    if (history?.state !== 'ready') {
      return [];
    }
    return [...history.data.visits]
      .sort((a, b) => Date.parse(b.arrivedAt) - Date.parse(a.arrivedAt))
      .map((visit) => ({ visit, badge: statusView(visit.status) }));
  });

  protected readonly ownerAvatar = computed(() => {
    const history = this.history();
    const name = history?.state === 'ready' ? history.data.car.ownerName : null;
    return { text: initials(name), color: avatarColor(name) };
  });

  protected display(car: Car | string | null): string {
    return typeof car === 'string' ? car : (car?.plateNumber ?? '');
  }

  protected select(event: MatAutocompleteSelectedEvent): void {
    const car = event.option.value as Car;
    this.term.set('');
    void this.router.navigate(['/reception/cars', car.plateNumber]);
  }

  protected openExact(): void {
    const plate = this.term().trim().toUpperCase();
    if (plate.length >= 4) {
      this.term.set('');
      void this.router.navigate(['/reception/cars', plate]);
    }
  }

  protected openPdf(car: Car): void {
    const target = window.open('', '_blank');
    this.openingPdf.set(true);
    this.api
      .historyPdf(car.plateNumber ?? car.vin)
      .pipe(map((blob) => URL.createObjectURL(blob)))
      .subscribe({
        next: (url) => {
          this.openingPdf.set(false);
          if (target) {
            target.location.href = url;
          } else {
            window.location.assign(url);
          }
          setTimeout(() => URL.revokeObjectURL(url), 60000);
        },
        error: () => {
          this.openingPdf.set(false);
          target?.close();
        },
      });
  }

  protected openInspection(visit: VisitDetails): void {
    if (this.canOpenInspection()) {
      void this.router.navigate(['/diagnostics/visits', visit.id]);
    }
  }
}
