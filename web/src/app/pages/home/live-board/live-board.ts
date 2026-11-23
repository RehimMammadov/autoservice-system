import { DatePipe } from '@angular/common';
import {
  Component,
  DestroyRef,
  ElementRef,
  computed,
  effect,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { map, timer } from 'rxjs';
import { Bay, Visit } from '../../../core/api/models';
import { LiveBoardService } from '../../../core/live/live-board.service';
import { statusView } from '../../../core/ui/labels';

interface BayTile {
  key: string;
  bay: Bay;
  car: string | null;
  client: string | null;
  badge: ReturnType<typeof statusView> | null;
  duration: string | null;
}

export function formatDuration(fromIso: string, now: number): string {
  const minutes = Math.max(0, Math.floor((now - Date.parse(fromIso)) / 60000));
  if (minutes < 60) {
    return `${minutes} min`;
  }
  const hours = Math.floor(minutes / 60);
  if (hours < 24) {
    return `${hours}h ${minutes % 60}m`;
  }
  return `${Math.floor(hours / 24)}d ${hours % 24}h`;
}

export const MIN_TILE_WIDTH = 280;
export const MIN_TILE_WIDTH_NARROW = 140;
export const TILE_GAP = 10;

export function tilesPerRow(count: number, width: number): number {
  if (count === 0 || width <= 0) {
    return 1;
  }
  const minWidth = width < 600 ? MIN_TILE_WIDTH_NARROW : MIN_TILE_WIDTH;
  const maxPerRow = Math.max(1, Math.floor((width + TILE_GAP) / (minWidth + TILE_GAP)));
  const rows = Math.ceil(count / maxPerRow);
  return Math.ceil(count / rows);
}

@Component({
  selector: 'app-live-board',
  imports: [DatePipe, MatIconModule, MatProgressSpinnerModule, MatTooltipModule],
  templateUrl: './live-board.html',
  styleUrl: './live-board.scss',
})
export class LiveBoardComponent {
  private readonly live = inject(LiveBoardService);

  readonly visits = input<Visit[]>([]);

  protected readonly board = toSignal(this.live.board$);
  protected readonly connection = toSignal(this.live.connection$, { initialValue: 'connecting' });
  private readonly now = toSignal(timer(0, 30000).pipe(map(() => Date.now())), {
    initialValue: Date.now(),
  });
  private readonly baysElement = viewChild<ElementRef<HTMLElement>>('baysGrid');
  private readonly baysWidth = signal(0);

  protected readonly perRow = computed(() => tilesPerRow(this.tiles().length, this.baysWidth()));

  constructor() {
    const observer = new ResizeObserver(([entry]) => this.baysWidth.set(entry.contentRect.width));
    effect(() => {
      const element = this.baysElement()?.nativeElement;
      observer.disconnect();
      if (element) {
        observer.observe(element);
      }
    });
    inject(DestroyRef).onDestroy(() => observer.disconnect());
  }

  protected readonly tiles = computed<BayTile[]>(() => {
    const board = this.board();
    if (!board) {
      return [];
    }
    const visits = new Map(this.visits().map((visit) => [visit.id, visit]));
    const now = this.now();
    return board.bays.map((bay) => {
      const visit = bay.visitId === null ? undefined : visits.get(bay.visitId);
      return {
        key: `${bay.id}-${bay.status}-${bay.visitId ?? ''}`,
        bay,
        car: visit ? `${visit.brand} ${visit.model}` : null,
        client: visit?.clientName ?? null,
        badge: visit ? statusView(visit.status) : null,
        duration: bay.occupiedSince ? formatDuration(bay.occupiedSince, now) : null,
      };
    });
  });

  protected readonly stats = computed(() => {
    const counter = this.board()?.counter;
    if (!counter) {
      return [];
    }
    return [
      { label: 'Cars in service', value: counter.inService, icon: 'directions_car', tone: 'primary' },
      { label: 'In bays', value: counter.inBays, icon: 'garage', tone: 'primary' },
      { label: 'Waiting queue', value: counter.waiting, icon: 'hourglass_top', tone: 'warning' },
      { label: 'Free bays', value: counter.freeBays, icon: 'check_circle', tone: 'success' },
      {
        label: 'Out of service',
        value: counter.outOfServiceBays,
        icon: 'block',
        tone: 'neutral',
        suffix: `of ${counter.totalBays}`,
      },
    ];
  });

  protected readonly connectionLabel = computed(() => {
    switch (this.connection()) {
      case 'live':
        return 'Live';
      case 'connecting':
        return 'Connecting';
      default:
        return 'Offline';
    }
  });
}
