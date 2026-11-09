import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  Router,
  RouterStateSnapshot,
  UrlTree,
  provideRouter,
} from '@angular/router';
import { Role } from './auth.models';
import { authGuard, roleGuard } from './auth.guards';
import { AuthService } from './auth.service';

describe('route guards', () => {
  let token: string | null;
  let roles: Role[];

  const state = (url: string) => ({ url }) as RouterStateSnapshot;
  const route = (data: Record<string, unknown> = {}) => ({ data }) as unknown as ActivatedRouteSnapshot;
  const urlOf = (result: unknown) => TestBed.inject(Router).serializeUrl(result as UrlTree);

  beforeEach(() => {
    token = null;
    roles = [];
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: {
            accessToken: () => token,
            hasAnyRole: (required?: Role[]) => !required || required.some((role) => roles.includes(role)),
          },
        },
      ],
    });
  });

  it('sends an anonymous user to login with the return url', () => {
    const result = TestBed.runInInjectionContext(() => authGuard(route(), state('/billing')));

    expect(urlOf(result)).toBe('/login?returnUrl=%2Fbilling');
  });

  it('lets a logged in user through', () => {
    token = 'jwt';

    expect(TestBed.runInInjectionContext(() => authGuard(route(), state('/home')))).toBe(true);
  });

  it('allows a route only for its roles', () => {
    roles = ['CASHIER'];
    const billing = route({ roles: ['ADMIN', 'CASHIER'] });
    const warehouse = route({ roles: ['ADMIN', 'WAREHOUSE'] });

    expect(TestBed.runInInjectionContext(() => roleGuard(billing, state('/billing')))).toBe(true);
    expect(urlOf(TestBed.runInInjectionContext(() => roleGuard(warehouse, state('/warehouse'))))).toBe(
      '/forbidden?from=%2Fwarehouse',
    );
  });
});
