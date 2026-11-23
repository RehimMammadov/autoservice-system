import {
  Component,
  DestroyRef,
  ElementRef,
  afterRenderEffect,
  inject,
  input,
  viewChild,
} from '@angular/core';
import { Chart, ChartConfiguration, registerables } from 'chart.js';

Chart.register(...registerables);

export function cssVar(name: string, fallback: string): string {
  const value = getComputedStyle(document.documentElement).getPropertyValue(name).trim();
  return value || fallback;
}

@Component({
  selector: 'app-chart',
  template: `<div class="frame" [style.height.px]="height()"><canvas #canvas [attr.aria-label]="label()" role="img"></canvas></div>`,
  styles: `
    :host {
      display: block;
      min-width: 0;
    }

    .frame {
      position: relative;
      width: 100%;
    }
  `,
})
export class ChartComponent {
  readonly config = input.required<ChartConfiguration>();
  readonly height = input(260);
  readonly label = input('Chart');

  private readonly canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private chart: Chart | null = null;

  constructor() {
    Chart.defaults.font.family = 'Inter, system-ui, sans-serif';
    Chart.defaults.color = cssVar('--app-text-muted', '#6b7280');

    afterRenderEffect(() => {
      const config = this.config();
      const element = this.canvas().nativeElement;
      this.chart?.destroy();
      this.chart = new Chart(element, {
        ...config,
        options: { responsive: true, maintainAspectRatio: false, ...config.options },
      });
    });
    inject(DestroyRef).onDestroy(() => this.chart?.destroy());
  }
}
