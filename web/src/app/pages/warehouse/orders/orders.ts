import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Subject, filter, finalize, switchMap } from 'rxjs';
import { SupplierOrder, SupplierOrderStatus } from '../../../core/api/models';
import { PartsApi } from '../../../core/api/parts.api';
import { remote } from '../../../core/api/remote';
import { ConfirmResult, confirmAction } from '../../../core/ui/confirm-dialog';
import { StatusView, humanize } from '../../../core/ui/labels';
import { Notifier } from '../../../core/ui/notifier';
import { NewOrderDialog } from '../new-order-dialog';

interface OrderTab {
  key: string;
  label: string;
  statuses: SupplierOrderStatus[] | null;
}

const TABS: OrderTab[] = [
  { key: 'open', label: 'Open', statuses: ['ORDERED'] },
  { key: 'delivered', label: 'Delivered', statuses: ['DELIVERED'] },
  { key: 'cancelled', label: 'Cancelled', statuses: ['CANCELLED'] },
  { key: 'all', label: 'All', statuses: null },
];

const STATUS: Record<SupplierOrderStatus, StatusView> = {
  ORDERED: { label: 'Ordered', tone: 'primary' },
  DELIVERED: { label: 'Delivered', tone: 'success' },
  CANCELLED: { label: 'Cancelled', tone: 'neutral' },
};

@Component({
  selector: 'app-orders',
  imports: [CurrencyPipe, DatePipe, MatButtonModule, MatIconModule, MatProgressSpinnerModule],
  templateUrl: './orders.html',
})
export class OrdersPage {
  private readonly api = inject(PartsApi);
  private readonly dialog = inject(MatDialog);
  private readonly notifier = inject(Notifier);
  private readonly reload$ = new Subject<void>();

  protected readonly tabs = TABS;
  protected readonly activeTab = signal('open');
  protected readonly busy = signal<number | null>(null);
  protected readonly orders = remote(() => this.api.orders(), this.reload$);

  private readonly all = computed(() => {
    const state = this.orders();
    return state.state === 'ready' ? state.data : [];
  });

  protected readonly counts = computed(() => {
    const counts: Record<string, number> = {};
    for (const tab of TABS) {
      counts[tab.key] = this.all().filter((order) => tab.statuses === null || tab.statuses.includes(order.status)).length;
    }
    return counts;
  });

  protected readonly rows = computed(() => {
    const tab = TABS.find((candidate) => candidate.key === this.activeTab()) ?? TABS[0];
    return this.all()
      .filter((order) => tab.statuses === null || tab.statuses.includes(order.status))
      .sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt))
      .map((order) => ({
        order,
        status: STATUS[order.status],
        reason: humanize(order.reason),
        urgent: order.reason === 'CUSTOMER_WAITING',
      }));
  });

  protected newOrder(): void {
    this.dialog
      .open<NewOrderDialog, void, SupplierOrder>(NewOrderDialog, { width: '640px', maxWidth: 'calc(100vw - 32px)' })
      .afterClosed()
      .pipe(filter((order): order is SupplierOrder => !!order))
      .subscribe((order) => {
        this.notifier.success(`Order #${order.id}: ${order.quantity} × ${order.partName} from ${order.supplierName}`);
        this.activeTab.set('open');
        this.reload$.next();
      });
  }

  protected deliver(order: SupplierOrder): void {
    this.act(
      order,
      `Receive order #${order.id}?`,
      `${order.quantity} × ${order.partName} from ${order.supplierName} go into stock. Repairs waiting for this part continue automatically.`,
      'Receive',
      false,
      () => this.api.deliver(order.id),
      `Order #${order.id} delivered, stock updated`,
    );
  }

  protected cancel(order: SupplierOrder): void {
    this.act(
      order,
      `Cancel order #${order.id}?`,
      `${order.quantity} × ${order.partName} will not be delivered by ${order.supplierName}.`,
      'Cancel order',
      true,
      () => this.api.cancel(order.id),
      `Order #${order.id} cancelled`,
    );
  }

  protected reload(): void {
    this.reload$.next();
  }

  private act(
    order: SupplierOrder,
    title: string,
    message: string,
    confirmLabel: string,
    danger: boolean,
    action: () => ReturnType<PartsApi['deliver']>,
    success: string,
  ): void {
    confirmAction(this.dialog, { title, message, confirmLabel, danger })
      .pipe(
        filter((result): result is ConfirmResult => result !== undefined),
        switchMap(() => {
          this.busy.set(order.id);
          return action().pipe(finalize(() => this.busy.set(null)));
        }),
      )
      .subscribe(() => {
        this.notifier.success(success);
        this.reload$.next();
      });
  }
}
