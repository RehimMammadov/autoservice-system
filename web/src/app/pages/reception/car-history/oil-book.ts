import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';
import { VisitDetails, VisitStatus } from '../../../core/api/models';

export const OIL_CHANGE_WORK = 'OIL_CHANGE';
const DONE: VisitStatus[] = ['READY', 'RELEASED'];

export interface OilChange {
  visitId: number;
  date: string;
  mileage: number | null;
  oil: string | null;
  oilQuantity: number | null;
  filter: string | null;
  interval: number | null;
}

export function oilChanges(visits: VisitDetails[]): OilChange[] {
  const changes = visits
    .filter((visit) => DONE.includes(visit.status))
    .flatMap((visit) =>
      visit.works
        .filter((work) => work.code === OIL_CHANGE_WORK)
        .map((work) => {
          const oil = work.parts.find((part) => part.category === 'ENGINE_OIL') ?? null;
          const filter = work.parts.find((part) => part.category === 'OIL_FILTER') ?? null;
          return {
            visitId: visit.id,
            date: visit.releasedAt ?? visit.arrivedAt,
            mileage: visit.mileage,
            oil: oil?.partName ?? null,
            oilQuantity: oil?.quantity ?? null,
            filter: filter?.partName ?? null,
            interval: null as number | null,
          };
        }),
    )
    .sort((a, b) => Date.parse(a.date) - Date.parse(b.date));
  for (let index = 1; index < changes.length; index++) {
    const previous = changes[index - 1].mileage;
    const current = changes[index].mileage;
    changes[index].interval = previous !== null && current !== null ? current - previous : null;
  }
  return changes.reverse();
}

@Component({
  selector: 'app-oil-book',
  imports: [DatePipe, DecimalPipe, MatIconModule, MatTooltipModule],
  template: `
    <section class="card">
      <div class="card-header">
        <div>
          <h2 class="card-title"><mat-icon>oil_barrel</mat-icon>Oil service book</h2>
          <p class="card-description">
            Engine oil changes done in the service, newest first. Next change every {{ interval() | number }} km.
          </p>
        </div>
        @if (last(); as change) {
          <span class="summary-chip">
            Last change <strong>{{ change.date | date: 'dd.MM.yyyy' }}</strong>
            @if (change.mileage !== null) {
              · <strong>{{ change.mileage | number }} km</strong>
            }
          </span>
        }
      </div>
      <div class="table-wrap">
        <table class="data-table">
          <thead>
            <tr>
              <th>#</th>
              <th>Date</th>
              <th>Mileage</th>
              <th>Engine oil</th>
              <th class="center">Oil filter</th>
              <th>Interval</th>
              <th>Next due</th>
              <th>Visit</th>
            </tr>
          </thead>
          <tbody>
            @for (change of changes(); track change.visitId; let index = $index) {
              <tr>
                <td class="muted">{{ changes().length - index }}</td>
                <td>{{ change.date | date: 'dd.MM.yyyy' }}</td>
                <td class="num">
                  @if (change.mileage !== null) {
                    {{ change.mileage | number }} km
                  } @else {
                    <span class="muted">-</span>
                  }
                </td>
                <td class="wrap">
                  @if (change.oil) {
                    <span class="row-text">
                      <strong>{{ change.oil }}</strong>
                      @if (change.oilQuantity !== null) {
                        <small>× {{ change.oilQuantity }}</small>
                      }
                    </span>
                  } @else {
                    <span class="muted">-</span>
                  }
                </td>
                <td class="center">
                  @if (change.filter) {
                    <span class="mark yes" [matTooltip]="change.filter" aria-label="Oil filter replaced">
                      <mat-icon>check</mat-icon>
                    </span>
                  } @else {
                    <span class="mark no" matTooltip="Oil filter not replaced" aria-label="Oil filter not replaced">
                      <mat-icon>close</mat-icon>
                    </span>
                  }
                </td>
                <td class="num">
                  @if (change.interval !== null) {
                    +{{ change.interval | number }} km
                  } @else {
                    <span class="muted">-</span>
                  }
                </td>
                <td class="num">
                  @if (index === 0 && change.mileage !== null) {
                    <strong>{{ change.mileage + interval() | number }} km</strong>
                  } @else {
                    <span class="muted">-</span>
                  }
                </td>
                <td class="muted">#{{ change.visitId }}</td>
              </tr>
            } @empty {
              <tr><td colspan="8" class="empty muted">No oil changes in the service yet</td></tr>
            }
          </tbody>
        </table>
      </div>
    </section>
  `,
  styles: `
    .center {
      text-align: center;
    }

    .num {
      font-variant-numeric: tabular-nums;
      white-space: nowrap;
    }

    .wrap {
      white-space: normal;
      min-width: 200px;
    }

    .mark {
      display: inline-grid;
      place-items: center;
      width: 26px;
      height: 26px;
      border-radius: 50%;
      color: #fff;
      vertical-align: middle;

      mat-icon {
        width: 18px;
        height: 18px;
        font-size: 18px;
        font-weight: 700;
      }
    }

    .mark.yes {
      background: var(--app-success);
      box-shadow: 0 0 0 4px var(--app-success-soft);
    }

    .mark.no {
      background: var(--app-danger);
      box-shadow: 0 0 0 4px var(--app-danger-soft);
    }
  `,
})
export class OilBook {
  readonly visits = input.required<VisitDetails[]>();
  readonly interval = input(10000);

  protected readonly changes = computed(() => oilChanges(this.visits()));
  protected readonly last = computed(() => this.changes()[0] ?? null);
}
