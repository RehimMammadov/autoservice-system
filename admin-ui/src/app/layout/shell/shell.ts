import { BreakpointObserver } from '@angular/cdk/layout';
import { DatePipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatTooltipModule } from '@angular/material/tooltip';
import {
  ActivatedRouteSnapshot,
  NavigationEnd,
  Router,
  RouterLink,
  RouterLinkActive,
  RouterOutlet,
} from '@angular/router';
import { filter, map, startWith } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { NAV_GROUPS } from '../../core/navigation';
import { avatarColor, initials } from '../../core/ui/labels';

interface PageInfo {
  title: string;
  group: string | null;
}

@Component({
  selector: 'app-shell',
  imports: [
    DatePipe,
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    MatButtonModule,
    MatIconModule,
    MatMenuModule,
    MatSidenavModule,
    MatTooltipModule,
  ],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly user = this.auth.user;
  protected readonly today = new Date();
  protected readonly collapsed = signal(false);
  protected readonly groups = computed(() =>
    NAV_GROUPS.map((group) => ({
      ...group,
      items: group.items.filter((item) => this.auth.hasAnyRole(item.roles)),
    })).filter((group) => group.items.length > 0),
  );
  protected readonly initials = computed(() => initials(this.user()?.fullName));
  protected readonly avatarColor = computed(() => avatarColor(this.user()?.username));
  protected readonly handset = toSignal(
    inject(BreakpointObserver)
      .observe('(max-width: 900px)')
      .pipe(map((state) => state.matches)),
    { initialValue: false },
  );
  protected readonly page = toSignal(
    this.router.events.pipe(
      filter((event) => event instanceof NavigationEnd),
      startWith(null),
      map(() => this.pageInfo(this.router.routerState.snapshot.root)),
    ),
    { initialValue: { title: '', group: null } },
  );

  protected toggleCollapsed(): void {
    this.collapsed.update((value) => !value);
  }

  protected logout(): void {
    this.auth.logout();
  }

  private pageInfo(root: ActivatedRouteSnapshot): PageInfo {
    let route = root;
    while (route.firstChild) {
      route = route.firstChild;
    }
    const path = `/${route.url.map((segment) => segment.path).join('/')}`;
    const group = NAV_GROUPS.find((candidate) =>
      candidate.items.some((item) => item.path === path),
    );
    const groupLabel = group && group !== NAV_GROUPS[0] ? group.label : null;
    return { title: (route.data['title'] as string) ?? '', group: groupLabel };
  }
}
