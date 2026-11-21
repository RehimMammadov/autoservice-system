import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatPaginatorModule } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router } from '@angular/router';
import { Subject, debounceTime, distinctUntilChanged, map } from 'rxjs';
import { ClientSummary } from '../../../core/api/models';
import { ReceptionApi } from '../../../core/api/reception.api';
import { remote } from '../../../core/api/remote';

export const CLIENTS_PAGE_SIZE = 20;

export function matchesClient(client: ClientSummary, query: string): boolean {
  if (!query) {
    return true;
  }
  const compact = query.replace(/[\s-]/g, '');
  return (
    client.fullName.toLowerCase().includes(query) ||
    client.phone.replace(/[\s-]/g, '').includes(compact) ||
    (client.email ?? '').toLowerCase().includes(query) ||
    client.cars.some(
      (car) =>
        (car.plateNumber ?? '').toLowerCase().replace(/[\s-]/g, '').includes(compact) ||
        `${car.brand} ${car.model}`.toLowerCase().includes(query),
    )
  );
}

@Component({
  selector: 'app-clients',
  imports: [DatePipe, MatButtonModule, MatIconModule, MatPaginatorModule, MatProgressSpinnerModule],
  templateUrl: './clients.html',
  styleUrl: './clients.scss',
})
export class ClientsPage {
  private readonly api = inject(ReceptionApi);
  private readonly router = inject(Router);
  private readonly reload$ = new Subject<void>();

  protected readonly pageSize = CLIENTS_PAGE_SIZE;
  protected readonly search = signal('');
  protected readonly pageIndex = signal(0);
  private readonly query = toSignal(
    toObservable(this.search).pipe(
      debounceTime(250),
      map((value) => value.trim().toLowerCase()),
      distinctUntilChanged(),
    ),
    { initialValue: '' },
  );

  protected readonly clients = remote(() => this.api.clientsOverview(), this.reload$);

  private readonly all = computed(() => {
    const state = this.clients();
    return state.state === 'ready' ? state.data : [];
  });

  private readonly filtered = computed(() => {
    const query = this.query();
    return this.all().filter((client) => matchesClient(client, query));
  });

  protected readonly total = computed(() => this.filtered().length);
  protected readonly count = computed(() => this.all().length);

  protected readonly rows = computed(() => {
    const start = this.pageIndex() * CLIENTS_PAGE_SIZE;
    return this.filtered().slice(start, start + CLIENTS_PAGE_SIZE);
  });

  constructor() {
    effect(() => {
      this.query();
      this.pageIndex.set(0);
    });
  }

  protected open(client: ClientSummary): void {
    void this.router.navigate(['/reception/clients', client.id]);
  }

  protected reload(): void {
    this.reload$.next();
  }
}
