import { HttpClient } from '@angular/common/http';
import { Component, inject, input } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { catchError, map, of, startWith, switchMap } from 'rxjs';

type Probe = { state: 'loading' } | { state: 'ready'; count: number } | { state: 'error' };

@Component({
  selector: 'app-section',
  imports: [MatCardModule, MatIconModule, MatProgressSpinnerModule],
  templateUrl: './section.html',
  styleUrl: './section.scss',
})
export class SectionPage {
  private readonly http = inject(HttpClient);

  readonly title = input.required<string>();
  readonly icon = input.required<string>();
  readonly description = input.required<string>();
  readonly probeUrl = input.required<string>();
  readonly probeLabel = input.required<string>();

  protected readonly probe = toSignal(
    toObservable(this.probeUrl).pipe(
      switchMap((url) =>
        this.http.get<unknown[]>(url).pipe(
          map((items): Probe => ({ state: 'ready', count: items.length })),
          catchError(() => of<Probe>({ state: 'error' })),
          startWith<Probe>({ state: 'loading' }),
        ),
      ),
    ),
    { initialValue: { state: 'loading' } as Probe },
  );
}
