import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { TokenResponse } from './auth.models';
import { AuthService } from './auth.service';
import { SESSION_KEY } from './session.storage';

const inOneHour = () => new Date(Date.now() + 3_600_000).toISOString();

const tokenResponse = (expiresAt = inOneHour()): TokenResponse => ({
  accessToken: 'header.payload.signature',
  tokenType: 'Bearer',
  expiresIn: 3600,
  expiresAt,
  user: { username: 'cashier', fullName: 'Front Desk Cashier', roles: ['CASHIER'], tokenExpiresAt: expiresAt },
});

describe('AuthService', () => {
  let http: HttpTestingController;

  const create = () => TestBed.inject(AuthService);

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('stores the session after a successful login', () => {
    const auth = create();
    let fullName = '';
    auth.login(' cashier ', 'secret').subscribe((user) => (fullName = user.fullName));

    const request = http.expectOne('/api/auth/login');
    expect(request.request.body).toEqual({ username: 'cashier', password: 'secret' });
    request.flush(tokenResponse());

    expect(fullName).toBe('Front Desk Cashier');
    expect(auth.isLoggedIn()).toBe(true);
    expect(auth.accessToken()).toBe('header.payload.signature');
    expect(localStorage.getItem(SESSION_KEY)).toContain('header.payload.signature');
  });

  it('checks roles of the current user', () => {
    const auth = create();
    auth.login('cashier', 'secret').subscribe();
    http.expectOne('/api/auth/login').flush(tokenResponse());

    expect(auth.hasAnyRole(['ADMIN', 'CASHIER'])).toBe(true);
    expect(auth.hasAnyRole(['WAREHOUSE'])).toBe(false);
    expect(auth.hasAnyRole(undefined)).toBe(true);
  });

  it('restores a valid session and drops an expired one', () => {
    localStorage.setItem(SESSION_KEY, JSON.stringify({ ...tokenResponse(), user: tokenResponse().user }));
    expect(create().isLoggedIn()).toBe(true);

    TestBed.resetTestingModule();
    localStorage.setItem(
      SESSION_KEY,
      JSON.stringify({ ...tokenResponse(new Date(Date.now() - 1000).toISOString()) }),
    );
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    expect(create().isLoggedIn()).toBe(false);
    expect(localStorage.getItem(SESSION_KEY)).toBeNull();
  });

  it('clears the session and goes to login on logout', () => {
    const auth = create();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    auth.login('cashier', 'secret').subscribe();
    http.expectOne('/api/auth/login').flush(tokenResponse());

    auth.logout('expired');

    expect(auth.isLoggedIn()).toBe(false);
    expect(localStorage.getItem(SESSION_KEY)).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { expired: true } });
  });
});
