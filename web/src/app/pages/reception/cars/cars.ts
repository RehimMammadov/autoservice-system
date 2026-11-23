import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatPaginatorModule } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router } from '@angular/router';
import { Subject, debounceTime, distinctUntilChanged, map } from 'rxjs';
import { CarSummary, VisitStatus } from '../../../core/api/models';
import { ReceptionApi } from '../../../core/api/reception.api';
import { remote } from '../../../core/api/remote';
import { humanize, statusView } from '../../../core/ui/labels';

export const CARS_PAGE_SIZE = 20;

const IN_SERVICE: VisitStatus[] = [
  'WAITING_BAY',
  'WAITING_INSPECTION',
  'INSPECTED',
  'WAITING_APPROVAL',
  'WAITING_PARTS',
  'IN_REPAIR',
  'READY',
];

export function isInService(summary: CarSummary): boolean {
  return summary.lastVisitStatus !== null && IN_SERVICE.includes(summary.lastVisitStatus);
}

export function matchesCar(summary: CarSummary, query: string): boolean {
  if (!query) {
    return true;
  }
  const compact = query.replace(/[\s-]/g, '');
  const car = summary.car;
  return (
    (car.plateNumber ?? '').toLowerCase().replace(/[\s-]/g, '').includes(compact) ||
    car.vin.toLowerCase().includes(compact) ||
    `${car.brand} ${car.model}`.toLowerCase().includes(query) ||
    car.ownerName.toLowerCase().includes(query) ||
    summary.ownerPhone.replace(/[\s-]/g, '').includes(compact)
  );
}

type CarTab = 'all' | 'in-service';

@Component({
  selector: 'app-cars',
  imports: [DatePipe, DecimalPipe, MatButtonModule, MatIconModule, MatPaginatorModule, MatProgressSpinnerModule],
  templateUrl: './cars.html',
  styleUrl: './cars.scss',
})
export class CarsPage {
  private readonly api = inject(ReceptionApi);
  private readonly router = inject(Router);
  private readonly reload$ = new Subject<void>();

  protected readonly humanize = humanize;
  protected readonly pageSize = CARS_PAGE_SIZE;
  protected readonly search = signal('');
  protected readonly tab = signal<CarTab>('all');
  protected readonly pageIndex = signal(0);
  private readonly query = toSignal(
    toObservable(this.search).pipe(
      debounceTime(250),
      map((value) => value.trim().toLowerCase()),
      distinctUntilChanged(),
    ),
    { initialValue: '' },
  );

  protected readonly cars = remote(() => this.api.carsOverview(), this.reload$);

  private readonly all = computed(() => {
    const state = this.cars();
    return state.state === 'ready' ? state.data : [];
  });

  protected readonly counts = computed(() => ({
    all: this.all().length,
    'in-service': this.all().filter(isInService).length,
  }));

  private readonly filtered = computed(() => {
    const query = this.query();
    const inServiceOnly = this.tab() === 'in-service';
    return this.all().filter((summary) => (!inServiceOnly || isInService(summary)) && matchesCar(summary, query));
  });

  protected readonly total = computed(() => this.filtered().length);

  protected readonly rows = computed(() => {
    const start = this.pageIndex() * CARS_PAGE_SIZE;
    return this.filtered()
      .slice(start, start + CARS_PAGE_SIZE)
      .map((summary) => ({
        summary,
        badge: summary.lastVisitStatus ? statusView(summary.lastVisitStatus) : null,
      }));
  });

  protected readonly tabs: { key: CarTab; label: string }[] = [
    { key: 'all', label: 'All cars' },
    { key: 'in-service', label: 'In service now' },
  ];

  constructor() {
    effect(() => {
      this.query();
      this.tab();
      this.pageIndex.set(0);
    });
  }

  protected open(summary: CarSummary): void {
    void this.router.navigate(['/reception/cars', summary.car.plateNumber ?? summary.car.vin]);
  }

  protected reload(): void {
    this.reload$.next();
  }
}
