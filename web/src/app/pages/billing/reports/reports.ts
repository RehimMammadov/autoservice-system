import { CurrencyPipe, DecimalPipe, formatDate } from '@angular/common';
import { Component, LOCALE_ID, computed, inject, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { ChartConfiguration } from 'chart.js';
import { catchError, combineLatest, debounceTime, map, of, startWith, switchMap } from 'rxjs';
import { BillingApi } from '../../../core/api/billing.api';
import { BillingReport } from '../../../core/api/models';
import { Remote } from '../../../core/api/remote';
import { ChartComponent, cssVar } from '../../../core/ui/chart';
import { humanize } from '../../../core/ui/labels';

type Preset = '7' | '30' | '90' | 'month' | 'custom';

const PALETTE = ['#3aaef0', '#6366f1', '#f59e0b', '#14b8a6', '#ef6f6c', '#8b5cf6'];

export function isoDate(date: Date): string {
  const offset = date.getTimezoneOffset() * 60000;
  return new Date(date.getTime() - offset).toISOString().slice(0, 10);
}

export function presetRange(preset: Exclude<Preset, 'custom'>, today = new Date()): { from: string; to: string } {
  if (preset === 'month') {
    return { from: isoDate(new Date(today.getFullYear(), today.getMonth(), 1)), to: isoDate(today) };
  }
  const from = new Date(today);
  from.setDate(today.getDate() - Number(preset) + 1);
  return { from: isoDate(from), to: isoDate(today) };
}

@Component({
  selector: 'app-reports',
  imports: [
    CurrencyPipe,
    DecimalPipe,
    MatButtonModule,
    MatButtonToggleModule,
    MatIconModule,
    MatProgressSpinnerModule,
    ChartComponent,
  ],
  templateUrl: './reports.html',
  styleUrl: './reports.scss',
})
export class ReportsPage {
  private readonly api = inject(BillingApi);
  private readonly locale = inject(LOCALE_ID);

  protected readonly preset = signal<Preset>('30');
  protected readonly from = signal(presetRange('30').from);
  protected readonly to = signal(presetRange('30').to);
  protected readonly humanize = humanize;

  protected readonly report = toSignal(
    combineLatest([toObservable(this.from), toObservable(this.to)]).pipe(
      debounceTime(300),
      switchMap(([from, to]) =>
        this.api.report(from, to).pipe(
          map((data): Remote<BillingReport> => ({ state: 'ready', data })),
          catchError(() => of<Remote<BillingReport>>({ state: 'error' })),
          startWith<Remote<BillingReport>>({ state: 'loading' }),
        ),
      ),
    ),
    { initialValue: { state: 'loading' } as Remote<BillingReport> },
  );

  protected readonly data = computed(() => {
    const report = this.report();
    return report.state === 'ready' ? report.data : null;
  });

  protected readonly dailyChart = computed<ChartConfiguration | null>(() => {
    const data = this.data();
    if (!data) {
      return null;
    }
    const primary = cssVar('--app-primary', PALETTE[0]);
    return {
      type: 'bar',
      data: {
        labels: data.daily.map((day) => formatDate(day.date, 'dd.MM', this.locale)),
        datasets: [
          {
            type: 'bar',
            label: 'Revenue (payments)',
            data: data.daily.map((day) => day.revenue),
            backgroundColor: primary,
            borderRadius: 4,
            maxBarThickness: 28,
          },
          {
            type: 'line',
            label: 'Invoiced',
            data: data.daily.map((day) => day.invoiced),
            borderColor: PALETTE[1],
            backgroundColor: PALETTE[1],
            tension: 0.3,
            pointRadius: 2,
          },
        ],
      },
      options: {
        interaction: { mode: 'index', intersect: false },
        plugins: { legend: { position: 'bottom' } },
        scales: { x: { grid: { display: false } }, y: { beginAtZero: true } },
      },
    } as ChartConfiguration;
  });

  protected readonly monthlyChart = computed<ChartConfiguration | null>(() => {
    const data = this.data();
    if (!data) {
      return null;
    }
    return {
      type: 'bar',
      data: {
        labels: data.monthly.map((month) => formatDate(`${month.month}-01`, 'MMM yyyy', this.locale)),
        datasets: [
          { label: 'Revenue', data: data.monthly.map((month) => month.revenue), backgroundColor: PALETTE[0], borderRadius: 6 },
          { label: 'Invoiced', data: data.monthly.map((month) => month.invoiced), backgroundColor: PALETTE[1], borderRadius: 6 },
        ],
      },
      options: {
        plugins: { legend: { position: 'bottom' } },
        scales: { x: { grid: { display: false } }, y: { beginAtZero: true } },
      },
    };
  });

  protected readonly methodsChart = computed<ChartConfiguration | null>(() => {
    const data = this.data();
    if (!data) {
      return null;
    }
    return {
      type: 'doughnut',
      data: {
        labels: data.paymentMethods.map((method) => humanize(method.method)),
        datasets: [
          {
            data: data.paymentMethods.map((method) => method.amount),
            backgroundColor: [PALETTE[0], PALETTE[3], PALETTE[2]],
            borderWidth: 0,
          },
        ],
      },
      options: { cutout: '65%', plugins: { legend: { position: 'bottom' } } },
    };
  });

  protected readonly faultsChart = computed<ChartConfiguration | null>(() => {
    const data = this.data();
    if (!data) {
      return null;
    }
    return {
      type: 'bar',
      data: {
        labels: data.topFaults.map((fault) => fault.title),
        datasets: [
          {
            label: 'Times repaired',
            data: data.topFaults.map((fault) => fault.count),
            backgroundColor: PALETTE[4],
            borderRadius: 4,
            maxBarThickness: 22,
          },
        ],
      },
      options: {
        indexAxis: 'y',
        plugins: { legend: { display: false } },
        scales: { x: { beginAtZero: true, ticks: { precision: 0 } }, y: { grid: { display: false } } },
      },
    };
  });

  protected readonly baysChart = computed<ChartConfiguration | null>(() => {
    const data = this.data();
    if (!data) {
      return null;
    }
    return {
      type: 'bar',
      data: {
        labels: data.bays.map((bay) => bay.bay),
        datasets: [
          {
            label: 'Utilization, %',
            data: data.bays.map((bay) => bay.utilizationPercent),
            backgroundColor: PALETTE[3],
            borderRadius: 4,
            maxBarThickness: 36,
          },
        ],
      },
      options: {
        plugins: { legend: { display: false } },
        scales: { x: { grid: { display: false } }, y: { beginAtZero: true, suggestedMax: 20 } },
      },
    };
  });

  protected choose(preset: Preset): void {
    this.preset.set(preset);
    if (preset !== 'custom') {
      const range = presetRange(preset);
      this.from.set(range.from);
      this.to.set(range.to);
    }
  }

  protected setFrom(value: string): void {
    if (value) {
      this.preset.set('custom');
      this.from.set(value);
    }
  }

  protected setTo(value: string): void {
    if (value) {
      this.preset.set('custom');
      this.to.set(value);
    }
  }
}
