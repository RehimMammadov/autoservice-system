import { Component, input } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-forbidden',
  imports: [MatButtonModule, MatIconModule, RouterLink],
  template: `
    <section class="card forbidden">
      <span class="icon"><mat-icon>lock</mat-icon></span>
      <h2>No access</h2>
      <p class="muted">
        Your role does not allow opening
        @if (from()) {
          <code>{{ from() }}</code>
        } @else {
          this page
        }
      </p>
      <a mat-flat-button routerLink="/home">
        <mat-icon>space_dashboard</mat-icon>
        Back to dashboard
      </a>
    </section>
  `,
  styles: `
    .forbidden {
      display: flex;
      flex-direction: column;
      align-items: center;
      gap: 8px;
      padding: 48px 16px;
      text-align: center;
    }

    .icon {
      display: grid;
      place-items: center;
      width: 56px;
      height: 56px;
      border-radius: 50%;
      background: var(--app-danger-soft);
      color: var(--app-danger);
    }

    h2 {
      font-size: 20px;
    }

    code {
      padding: 2px 6px;
      border-radius: 6px;
      background: var(--app-surface-muted);
    }
  `,
})
export class ForbiddenPage {
  readonly from = input<string>();
}
