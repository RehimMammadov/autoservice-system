import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router } from '@angular/router';
import { Subject, debounceTime, distinctUntilChanged, map, skip } from 'rxjs';
import { DiagnosticsApi } from '../../../core/api/diagnostics.api';
import { InspectionStatus, InspectionSummary } from '../../../core/api/models';
import { remote } from '../../../core/api/remote';
import { LiveBoardService } from '../../../core/live/live-board.service';
import { avatarColor, initials, statusView } from '../../../core/ui/labels';

interface InspectionTab {
  key: string;
  label: string;
  statuses: InspectionStatus[] | null;
}

const TABS: InspectionTab[] = [
  { key: 'progress', label: 'In progress', statuses: ['IN_PROGRESS'] },
  { key: 'approval', label: 'Awaiting approval', statuses: ['COMPLETED'] },
  { key: 'approved', label: 'Approved', statuses: ['APPROVED'] },
  { key: 'repair', label: 'In repair', statuses: ['IN_REPAIR'] },
  { key: 'repaired', label: 'Repaired', statuses: ['REPAIRED'] },
  { key: 'closed', label: 'Closed', statuses: ['CLOSED', 'CANCELLED', 'REJECTED'] },
  { key: 'all', label: 'All', statuses: null },
];

@Component({
  selector: 'app-inspections',
  imports: [DatePipe, MatButtonModule, MatIconModule, MatProgressSpinnerModule],
  templateUrl: './inspections.html',
})
export class InspectionsPage {
  private readonly api = inject(DiagnosticsApi);
  private readonly router = inject(Router);
  private readonly reload$ = new Subject<void>();

  protected readonly tabs = TABS;
  protected readonly activeTab = signal('progress');
  protected readonly search = signal('');
  private readonly query = toSignal(
    toObservable(this.search).pipe(
      debounceTime(250),
      map((value) => value.trim().toLowerCase()),
      distinctUntilChanged(),
    ),
    { initialValue: '' },
  );

  protected readonly inspections = remote(() => this.api.inspections(), this.reload$);

  private readonly all = computed(() => {
    const state = this.inspections();
    return state.state === 'ready' ? state.data : [];
  });

  protected readonly counts = computed(() => {
    const counts: Record<string, number> = {};
    for (const tab of TABS) {
      counts[tab.key] = this.all().filter((inspection) => this.inTab(inspection, tab)).length;
    }
    return counts;
  });

  protected readonly rows = computed(() => {
    const tab = TABS.find((candidate) => candidate.key === this.activeTab()) ?? TABS[0];
    const query = this.query();
    return this.all()
      .filter((inspection) => this.inTab(inspection, tab))
      .filter(
        (inspection) =>
          !query ||
          [inspection.plateNumber, inspection.inspectorName, `#${inspection.visitId}`].some((value) =>
            value.toLowerCase().includes(query),
          ),
      )
      .sort((a, b) => Date.parse(b.startedAt) - Date.parse(a.startedAt))
      .map((inspection) => ({
        inspection,
        avatar: initials(inspection.inspectorName),
        color: avatarColor(inspection.inspectorName),
        badge: statusView(inspection.status),
      }));
  });

  constructor() {
    inject(LiveBoardService)
      .counter$.pipe(skip(1), debounceTime(500), takeUntilDestroyed())
      .subscribe(() => this.reload$.next());
  }

  protected open(inspection: InspectionSummary): void {
    void this.router.navigate(['/diagnostics/inspections', inspection.id]);
  }

  protected reload(): void {
    this.reload$.next();
  }

  private inTab(inspection: InspectionSummary, tab: InspectionTab): boolean {
    return tab.statuses === null || tab.statuses.includes(inspection.status);
  }
}
