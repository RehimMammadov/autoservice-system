import { CurrencyPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Subject, debounceTime, distinctUntilChanged, filter, map } from 'rxjs';
import { StockPart } from '../../../core/api/models';
import { PartsApi } from '../../../core/api/parts.api';
import { remote } from '../../../core/api/remote';
import { Notifier } from '../../../core/ui/notifier';
import { StockAction, StockDialog, StockDialogData } from '../stock-dialog';

type PartsTab = 'all' | 'low' | 'out';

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

  protected readonly activeTab = signal<PartsTab>('all');
  protected readonly search = signal('');
  private readonly query = toSignal(
    toObservable(this.search).pipe(
      debounceTime(250),
      map((value) => value.trim().toLowerCase()),
      distinctUntilChanged(),
    ),
    { initialValue: '' },
  );

  protected readonly parts = remote(() => this.api.parts(), this.reload$);

  private readonly all = computed(() => {
    const state = this.parts();
    return state.state === 'ready' ? state.data : [];
  });

  protected readonly counts = computed(() => ({
    all: this.all().length,
    low: this.all().filter((part) => part.lowStock).length,
    out: this.all().filter((part) => part.availableQuantity <= 0).length,
  }));

  protected readonly stockValue = computed(() =>
    this.all().reduce((sum, part) => sum + part.price * part.stockQuantity, 0),
  );

  protected readonly rows = computed(() => {
    const tab = this.activeTab();
    const query = this.query();
    return this.all()
      .filter((part) => tab === 'all' || (tab === 'low' ? part.lowStock : part.availableQuantity <= 0))
      .filter(
        (part) =>
          !query ||
          part.partNumber.toLowerCase().includes(query) ||
          part.name.toLowerCase().includes(query),
      )
      .sort((a, b) => Number(b.lowStock) - Number(a.lowStock) || a.partNumber.localeCompare(b.partNumber))
      .map((part) => ({
        part,
        fill: Math.min(100, Math.round((part.availableQuantity / Math.max(part.minStockLevel * 2, 1)) * 100)),
      }));
  });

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
}
