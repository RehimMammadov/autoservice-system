import { HttpClient, HttpContext } from '@angular/common/http';
import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, map } from 'rxjs';
import { SKIP_ERROR_NOTIFICATION } from '../http/http-context';
import { CurrentUser, Role, Session, TokenResponse } from './auth.models';
import { SESSION_KEY, isExpired, readSession, writeSession } from './session.storage';

export type LogoutReason = 'manual' | 'expired';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly session = signal<Session | null>(readSession());
  private expiryTimer: ReturnType<typeof setTimeout> | undefined;

  readonly user = computed<CurrentUser | null>(() => this.session()?.user ?? null);
  readonly isLoggedIn = computed(() => this.session() !== null);
  readonly expiresAt = computed(() => this.session()?.expiresAt ?? null);

  constructor() {
    this.scheduleExpiry(this.session());
    const onStorage = (event: StorageEvent) => this.syncFromOtherTab(event);
    window.addEventListener('storage', onStorage);
    inject(DestroyRef).onDestroy(() => {
      window.removeEventListener('storage', onStorage);
      clearTimeout(this.expiryTimer);
    });
  }

  login(username: string, password: string): Observable<CurrentUser> {
    return this.http
      .post<TokenResponse>(
        '/api/auth/login',
        { username: username.trim(), password },
        { context: new HttpContext().set(SKIP_ERROR_NOTIFICATION, true) },
      )
      .pipe(
        map((response) => {
          this.setSession({
            accessToken: response.accessToken,
            expiresAt: response.expiresAt,
            user: response.user,
          });
          return response.user;
        }),
      );
  }

  logout(reason: LogoutReason = 'manual'): void {
    this.setSession(null);
    void this.router.navigate(['/login'], {
      queryParams: reason === 'expired' ? { expired: true } : {},
    });
  }

  accessToken(): string | null {
    const session = this.session();
    if (!session) {
      return null;
    }
    if (isExpired(session)) {
      this.logout('expired');
      return null;
    }
    return session.accessToken;
  }

  hasAnyRole(roles: readonly Role[] | undefined): boolean {
    if (!roles || roles.length === 0) {
      return this.isLoggedIn();
    }
    const user = this.user();
    return user !== null && user.roles.some((role) => roles.includes(role));
  }

  private setSession(session: Session | null): void {
    writeSession(session);
    this.session.set(session);
    this.scheduleExpiry(session);
  }

  private scheduleExpiry(session: Session | null): void {
    clearTimeout(this.expiryTimer);
    if (!session) {
      return;
    }
    const delay = new Date(session.expiresAt).getTime() - Date.now();
    this.expiryTimer = setTimeout(() => this.logout('expired'), Math.max(delay, 0));
  }

  private syncFromOtherTab(event: StorageEvent): void {
    if (event.key !== SESSION_KEY) {
      return;
    }
    const session = readSession();
    this.session.set(session);
    this.scheduleExpiry(session);
    if (!session) {
      void this.router.navigate(['/login']);
    }
  }
}
