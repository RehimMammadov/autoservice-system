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
import { PartRequestCounter } from '../../core/api/part-request-counter';
import { NAV_GROUPS, NavItem, findNavMatch } from '../../core/navigation';
import { avatarColor, initials } from '../../core/ui/labels';
import { NotificationBell } from '../notification-bell/notification-bell';

interface Crumb {
  label: string;
  link: string | null;
}

interface PageInfo {
  title: string;
  crumbs: Crumb[];
  section: string | null;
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
    NotificationBell,
  ],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly counter = inject(PartRequestCounter);

  protected readonly user = this.auth.user;
  protected readonly today = new Date();
  protected readonly collapsed = signal(false);
  protected readonly groups = computed(() =>
    NAV_GROUPS.map((group) => ({
      ...group,
      items: group.items
        .filter((item) => this.auth.hasAnyRole(item.roles))
        .map((item) => ({
          ...item,
          children: item.children?.filter((child) => this.auth.hasAnyRole(child.roles)) ?? [],
        })),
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
    { initialValue: { title: '', crumbs: [], section: null } as PageInfo },
  );

  constructor() {
    if (this.auth.hasAnyRole(['ADMIN', 'WAREHOUSE'])) {
      this.counter.start();
    }
  }

  protected count(item: NavItem): number {
    if (item.counter === 'partRequests') {
      return this.counter.open();
    }
    return (item.children ?? []).reduce((sum, child) => sum + this.count(child), 0);
  }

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
    const title = (route.data['title'] as string) ?? '';
    const match = findNavMatch(this.router.url);
    const crumbs: Crumb[] = [{ label: 'AutoService', link: '/home' }];
    if (match && match.group !== NAV_GROUPS[0]) {
      crumbs.push({ label: match.group.label, link: null });
      if (match.item.label !== title) {
        crumbs.push({ label: match.item.label, link: match.item.path });
      }
    }
    return { title, crumbs, section: match?.item.path ?? null };
  }
}
