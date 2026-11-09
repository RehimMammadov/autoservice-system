import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { RouterLink } from '@angular/router';
import { EMPTY, Observable, Subject, debounceTime, distinctUntilChanged, map, skip } from 'rxjs';
import { CarsInService, InspectionSummary, Invoice, SparePart, Visit, VisitStatus } from '../../core/api/models';
import { Remote, remote } from '../../core/api/remote';
import { Role } from '../../core/auth/auth.models';
import { AuthService } from '../../core/auth/auth.service';
import { LiveBoardService } from '../../core/live/live-board.service';
import { NAV_ITEMS } from '../../core/navigation';
import { StatusView, avatarColor, initials, statusView } from '../../core/ui/labels';
import { LiveBoardComponent } from './live-board/live-board';

interface PanelItem {
  id: number | string;
  title: string;
  subtitle: string;
  avatar: string;
  color: string;
  badge: StatusView;
}

interface Panel {
  key: string;
  title: string;
  icon: string;
  link: string | null;
  linkLabel: string;
  state: Remote<unknown>['state'];
  total: number;
  items: PanelItem[];
  empty: string;
}

interface VisitTab {
  key: string;
  label: string;
  statuses: VisitStatus[] | null;
}

const PANEL_SIZE = 3;
const FINISHED_INSPECTIONS = new Set(['CLOSED', 'CANCELLED']);

const VISIT_TABS: VisitTab[] = [
  { key: 'all', label: 'All', statuses: null },
  { key: 'waiting', label: 'Waiting', statuses: ['WAITING_BAY', 'WAITING_INSPECTION'] },
  { key: 'approval', label: 'Diagnosis', statuses: ['INSPECTED', 'WAITING_APPROVAL'] },
  { key: 'parts', label: 'Waiting parts', statuses: ['WAITING_PARTS'] },
  { key: 'repair', label: 'In repair', statuses: ['IN_REPAIR'] },
  { key: 'ready', label: 'Ready', statuses: ['READY'] },
];

@Component({
  selector: 'app-home',
  imports: [
    DatePipe,
    RouterLink,
    MatButtonModule,
    MatIconModule,
    MatProgressSpinnerModule,
    LiveBoardComponent,
  ],
  templateUrl: './home.html',
  styleUrl: './home.scss',
})
export class HomePage {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly reload$ = new Subject<void>();

  protected readonly tabs = VISIT_TABS;
  protected readonly activeTab = signal('all');
  protected readonly newestFirst = signal(true);
  protected readonly search = signal('');
  private readonly query = toSignal(
    toObservable(this.search).pipe(
      debounceTime(250),
      map((value) => value.trim().toLowerCase()),
      distinctUntilChanged(),
    ),
    { initialValue: '' },
  );

  private readonly carsInService = remote(
    () => this.http.get<CarsInService>('/api/reception/cars/in-service'),
    this.reload$,
  );
  private readonly inspections = remote(
    () => this.readable<InspectionSummary[]>('/api/diagnostics/inspections', ['ADMIN', 'MECHANIC', 'WAREHOUSE', 'CASHIER']),
    this.reload$,
  );
  private readonly lowStock = remote(
    () => this.readable<SparePart[]>('/api/parts/low-stock', ['ADMIN', 'WAREHOUSE', 'MECHANIC']),
    this.reload$,
  );
  private readonly invoices = remote(
    () => this.readable<Invoice[]>('/api/billing/invoices', ['ADMIN', 'CASHIER']),
    this.reload$,
  );

  protected readonly panels = computed<Panel[]>(() => {
    const panels: Panel[] = [this.receptionPanel(), this.diagnosticsPanel()];
    if (this.auth.hasAnyRole(['ADMIN', 'WAREHOUSE', 'MECHANIC'])) {
      panels.push(this.warehousePanel());
    }
    if (this.auth.hasAnyRole(['ADMIN', 'CASHIER'])) {
      panels.push(this.billingPanel());
    }
    return panels;
  });

  protected readonly visitsState = computed(() => this.carsInService().state);
  protected readonly visits = computed(() => {
    const cars = this.carsInService();
    return cars.state === 'ready' ? cars.data.visits : [];
  });
  protected readonly tabCounts = computed(() => {
    const counts: Record<string, number> = {};
    for (const tab of VISIT_TABS) {
      counts[tab.key] = this.visits().filter((visit) => this.inTab(visit, tab)).length;
    }
    return counts;
  });
  protected readonly rows = computed(() => {
    const tab = VISIT_TABS.find((candidate) => candidate.key === this.activeTab()) ?? VISIT_TABS[0];
    const query = this.query();
    const direction = this.newestFirst() ? -1 : 1;
    return this.visits()
      .filter((visit) => this.inTab(visit, tab))
      .filter((visit) => !query || this.matches(visit, query))
      .sort((a, b) => direction * (Date.parse(a.arrivedAt) - Date.parse(b.arrivedAt)))
      .map((visit) => ({
        ...visit,
        avatar: initials(visit.clientName),
        color: avatarColor(visit.clientName),
        badge: statusView(visit.status),
      }));
  });

  constructor() {
    inject(LiveBoardService)
      .counter$.pipe(skip(1), debounceTime(500), takeUntilDestroyed())
      .subscribe(() => this.reload$.next());
  }

  protected reload(): void {
    this.reload$.next();
  }

  protected toggleSort(): void {
    this.newestFirst.update((value) => !value);
  }

  private readable<T>(url: string, roles: Role[]): Observable<T> {
    return this.auth.hasAnyRole(roles) ? this.http.get<T>(url) : EMPTY;
  }

  private sectionLink(path: string): string | null {
    const item = NAV_ITEMS.find((candidate) => candidate.path === path);
    return item && this.auth.hasAnyRole(item.roles) ? path : null;
  }

  private inTab(visit: Visit, tab: VisitTab): boolean {
    return tab.statuses === null || tab.statuses.includes(visit.status);
  }

  private matches(visit: Visit, query: string): boolean {
    return [visit.plateNumber, visit.clientName, visit.brand, visit.model, visit.bayName]
      .filter(Boolean)
      .some((value) => value!.toLowerCase().includes(query));
  }

  private receptionPanel(): Panel {
    const cars = this.carsInService();
    const visits = cars.state === 'ready' ? cars.data.visits : [];
    return {
      key: 'reception',
      title: 'Reception',
      icon: 'garage',
      link: this.sectionLink('/reception'),
      linkLabel: 'Open reception',
      state: cars.state,
      total: cars.state === 'ready' ? cars.data.count : 0,
      empty: 'No cars in service',
      items: [...visits]
        .sort((a, b) => Date.parse(b.arrivedAt) - Date.parse(a.arrivedAt))
        .slice(0, PANEL_SIZE)
        .map((visit) => ({
          id: visit.id,
          title: `${visit.brand} ${visit.model}`,
          subtitle: `${visit.plateNumber} · ${visit.clientName}`,
          avatar: initials(visit.clientName),
          color: avatarColor(visit.clientName),
          badge: statusView(visit.status),
        })),
    };
  }

  private diagnosticsPanel(): Panel {
    const inspections = this.inspections();
    const open =
      inspections.state === 'ready'
        ? inspections.data.filter((inspection) => !FINISHED_INSPECTIONS.has(inspection.status))
        : [];
    return {
      key: 'diagnostics',
      title: 'Diagnostics',
      icon: 'build',
      link: this.sectionLink('/diagnostics'),
      linkLabel: 'Open diagnostics',
      state: inspections.state,
      total: open.length,
      empty: 'No open inspections',
      items: open.slice(0, PANEL_SIZE).map((inspection) => ({
        id: inspection.id,
        title: inspection.plateNumber,
        subtitle: `Visit #${inspection.visitId} · ${inspection.inspectorName}`,
        avatar: initials(inspection.inspectorName),
        color: avatarColor(inspection.inspectorName),
        badge: statusView(inspection.status),
      })),
    };
  }

  private warehousePanel(): Panel {
    const parts = this.lowStock();
    const items = parts.state === 'ready' ? parts.data : [];
    return {
      key: 'warehouse',
      title: 'Low stock',
      icon: 'inventory_2',
      link: this.sectionLink('/warehouse'),
      linkLabel: 'Open warehouse',
      state: parts.state,
      total: items.length,
      empty: 'All parts are above minimum',
      items: items.slice(0, PANEL_SIZE).map((part) => ({
        id: part.id,
        title: part.name,
        subtitle: `${part.partNumber} · ${part.availableQuantity} left, min ${part.minStockLevel}`,
        avatar: initials(part.name),
        color: avatarColor(part.partNumber),
        badge: { label: 'Reorder', tone: 'neutral' },
      })),
    };
  }

  private billingPanel(): Panel {
    const invoices = this.invoices();
    const items = invoices.state === 'ready' ? invoices.data : [];
    return {
      key: 'billing',
      title: 'Invoices',
      icon: 'receipt_long',
      link: this.sectionLink('/billing'),
      linkLabel: 'Open billing',
      state: invoices.state,
      total: items.length,
      empty: 'No invoices yet',
      items: [...items]
        .sort((a, b) => Date.parse(b.issuedAt) - Date.parse(a.issuedAt))
        .slice(0, PANEL_SIZE)
        .map((invoice) => ({
          id: invoice.id,
          title: invoice.client.name,
          subtitle: `${invoice.number} · ${invoice.total} ${invoice.currency}`,
          avatar: initials(invoice.client.name),
          color: avatarColor(invoice.client.name),
          badge: statusView(invoice.status),
        })),
    };
  }
}
