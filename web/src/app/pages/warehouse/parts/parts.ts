import { CurrencyPipe } from '@angular/common';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatPaginatorModule } from '@angular/material/paginator';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Subject, catchError, debounceTime, distinctUntilChanged, filter, map, of } from 'rxjs';
import { PartGroupInfo, StockPart, Supplier } from '../../../core/api/models';
import { PartsApi } from '../../../core/api/parts.api';
import { remote } from '../../../core/api/remote';
import { AuthService } from '../../../core/auth/auth.service';
import { Notifier } from '../../../core/ui/notifier';
import { PartDialog, PartDialogData } from '../part-dialog';
import { StockAction, StockDialog, StockDialogData } from '../stock-dialog';

type PartsTab = 'all' | 'low' | 'out';

export const PARTS_PAGE_SIZE = 20;

const SUCCESS_MESSAGES: Record<StockAction, string> = {
  delivery: 'Delivery received',
  writeoff: 'Parts written off',
  order: 'Supplier order created',
};

@Component({
  selector: 'app-parts',
  imports: [
    CurrencyPipe,
    MatButtonModule,
    MatIconModule,
    MatMenuModule,
    MatPaginatorModule,
    MatProgressSpinnerModule,
    MatTooltipModule,
  ],
  templateUrl: './parts.html',
  styleUrl: './parts.scss',
})
export class PartsPage {
  private readonly api = inject(PartsApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  private readonly reload$ = new Subject<void>();

  private readonly auth = inject(AuthService);

  protected readonly canManage = computed(() => this.auth.hasAnyRole(['ADMIN', 'WAREHOUSE']));
  protected readonly activeTab = signal<PartsTab>('all');
  protected readonly search = signal('');
  protected readonly group = signal('');
  protected readonly category = signal('');
  protected readonly brand = signal('');
  protected readonly pageIndex = signal(0);
  protected readonly pageSize = PARTS_PAGE_SIZE;
  private readonly query = toSignal(
    toObservable(this.search).pipe(
      debounceTime(250),
      map((value) => value.trim().toLowerCase()),
      distinctUntilChanged(),
    ),
    { initialValue: '' },
  );

  protected readonly parts = remote(() => this.api.parts(), this.reload$);
  protected readonly groups = toSignal(this.api.categories().pipe(catchError(() => of<PartGroupInfo[]>([]))), {
    initialValue: [] as PartGroupInfo[],
  });
  private readonly suppliers = toSignal(this.api.suppliers().pipe(catchError(() => of<Supplier[]>([]))), {
    initialValue: [] as Supplier[],
  });

  private readonly all = computed(() => {
    const state = this.parts();
    return state.state === 'ready' ? state.data : [];
  });

  protected readonly groupCounts = computed(() => {
    const counts = new Map<string, number>();
    this.all().forEach((part) => counts.set(part.group, (counts.get(part.group) ?? 0) + 1));
    return counts;
  });

  protected readonly subcategories = computed(
    () => this.groups().find((group) => group.group === this.group())?.categories ?? [],
  );

  protected readonly brands = computed(() => {
    const group = this.group();
    const category = this.category();
    return this.brandsOf(
      this.all()
        .filter((part) => !group || part.group === group)
        .filter((part) => !category || part.category === category),
    );
  });

  protected readonly counts = computed(() => ({
    all: this.all().length,
    low: this.all().filter((part) => part.lowStock).length,
    out: this.all().filter((part) => part.availableQuantity <= 0).length,
  }));

  protected readonly stockValue = computed(() =>
    this.all().reduce((sum, part) => sum + part.price * part.stockQuantity, 0),
  );

  private readonly filtered = computed(() => {
    const tab = this.activeTab();
    const query = this.query();
    const group = this.group();
    const category = this.category();
    const brand = this.brand();
    return this.all()
      .filter((part) => !group || part.group === group)
      .filter((part) => !category || part.category === category)
      .filter((part) => !brand || part.brand === brand)
      .filter((part) => tab === 'all' || (tab === 'low' ? part.lowStock : part.availableQuantity <= 0))
      .filter(
        (part) =>
          !query ||
          part.partNumber.toLowerCase().includes(query) ||
          part.name.toLowerCase().includes(query) ||
          (part.brand ?? '').toLowerCase().includes(query) ||
          (part.supplierName ?? '').toLowerCase().includes(query),
      )
      .sort((a, b) => Number(b.lowStock) - Number(a.lowStock) || a.partNumber.localeCompare(b.partNumber))
      .map((part) => ({
        part,
        fill: Math.min(100, Math.round((part.availableQuantity / Math.max(part.minStockLevel * 2, 1)) * 100)),
      }));
  });

  protected readonly total = computed(() => this.filtered().length);

  protected readonly rows = computed(() => {
    const start = this.pageIndex() * PARTS_PAGE_SIZE;
    return this.filtered().slice(start, start + PARTS_PAGE_SIZE);
  });

  constructor() {
    effect(() => {
      this.activeTab();
      this.query();
      this.group();
      this.category();
      this.brand();
      this.pageIndex.set(0);
    });
  }

  protected selectGroup(value: string): void {
    this.group.set(value);
    this.category.set('');
    this.resetBrandIfHidden();
  }

  protected selectCategory(value: string): void {
    this.category.set(value);
    this.resetBrandIfHidden();
  }

  protected editPart(part: StockPart | null): void {
    this.dialog
      .open<PartDialog, PartDialogData, StockPart>(PartDialog, {
        data: { part, groups: this.groups(), suppliers: this.suppliers(), brands: this.brandsOf(this.all()) },
        width: '640px',
        maxWidth: 'calc(100vw - 32px)',
      })
      .afterClosed()
      .pipe(filter((saved): saved is StockPart => !!saved))
      .subscribe((saved) => {
        this.notifier.success(`${part ? 'Part updated' : 'Part added'}: ${saved.partNumber}`);
        this.reload$.next();
      });
  }

  protected open(action: StockAction, part: StockPart): void {
    this.dialog
      .open<StockDialog, StockDialogData, boolean>(StockDialog, {
        data: { action, part },
        width: '480px',
        maxWidth: 'calc(100vw - 32px)',
      })
      .afterClosed()
      .pipe(filter((done) => done === true))
      .subscribe(() => {
        this.notifier.success(`${SUCCESS_MESSAGES[action]}: ${part.partNumber}`);
        this.reload$.next();
      });
  }

  protected reload(): void {
    this.reload$.next();
  }

  private resetBrandIfHidden(): void {
    if (this.brand() && !this.brands().includes(this.brand())) {
      this.brand.set('');
    }
  }

  private brandsOf(parts: StockPart[]): string[] {
    return [...new Set(parts.map((part) => part.brand).filter((brand): brand is string => !!brand))].sort((a, b) =>
      a.localeCompare(b),
    );
  }
}
