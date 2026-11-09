import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../auth/auth.service';
import { Notifier } from '../ui/notifier';
import {
  CORRELATION_ID_HEADER,
  authInterceptor,
  correlationIdInterceptor,
  errorInterceptor,
} from './interceptors';

describe('HTTP interceptors', () => {
  let http: HttpTestingController;
  let client: HttpClient;
  let token: string | null;
  const logout = vi.fn();
  const notifyError = vi.fn();

  beforeEach(() => {
    token = 'jwt-token';
    logout.mockReset();
    notifyError.mockReset();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(
          withInterceptors([correlationIdInterceptor, authInterceptor, errorInterceptor]),
        ),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { accessToken: () => token, logout } },
        { provide: Notifier, useValue: { error: notifyError, success: vi.fn() } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    client = TestBed.inject(HttpClient);
  });

  afterEach(() => http.verify());

  it('adds the bearer token and a correlation id to API calls', () => {
    client.get('/api/reception/visits').subscribe();

    const request = http.expectOne('/api/reception/visits').request;
    expect(request.headers.get('Authorization')).toBe('Bearer jwt-token');
    expect(request.headers.get(CORRELATION_ID_HEADER)).toMatch(/^[0-9a-f-]{36}$/);
  });

  it('does not send a token to the login endpoint', () => {
    client.post('/api/auth/login', {}).subscribe();

    expect(http.expectOne('/api/auth/login').request.headers.has('Authorization')).toBe(false);
  });

  it('logs out when the gateway answers 401', () => {
    client.post('/api/parts', {}).subscribe({ error: () => undefined });

    http.expectOne('/api/parts').flush({ detail: 'expired' }, { status: 401, statusText: 'Unauthorized' });

    expect(logout).toHaveBeenCalledWith('expired');
  });

  it('shows the ProblemDetail message on 403', () => {
    client.post('/api/parts', {}).subscribe({ error: () => undefined });

    http
      .expectOne('/api/parts')
      .flush(
        { title: 'Forbidden', detail: "User 'cashier' is not allowed to POST /api/parts" },
        { status: 403, statusText: 'Forbidden' },
      );

    expect(notifyError).toHaveBeenCalledWith("User 'cashier' is not allowed to POST /api/parts");
    expect(logout).not.toHaveBeenCalled();
  });
});
