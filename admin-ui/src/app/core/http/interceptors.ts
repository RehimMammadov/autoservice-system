import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, retry, throwError, timer } from 'rxjs';
import { AuthService } from '../auth/auth.service';
import { Notifier } from '../ui/notifier';
import { SKIP_ERROR_NOTIFICATION } from './http-context';
import { errorMessage } from './problem';

export const CORRELATION_ID_HEADER = 'X-Correlation-Id';
const LOGIN_URL = '/api/auth/login';
const RETRY_COUNT = 2;
const TRANSIENT_STATUSES = new Set([0, 502, 503, 504]);

const isApiRequest = (request: HttpRequest<unknown>) => request.url.startsWith('/api/');

export const correlationIdInterceptor: HttpInterceptorFn = (request, next) => {
  if (!isApiRequest(request) || request.headers.has(CORRELATION_ID_HEADER)) {
    return next(request);
  }
  return next(request.clone({ setHeaders: { [CORRELATION_ID_HEADER]: crypto.randomUUID() } }));
};

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  if (!isApiRequest(request) || request.url === LOGIN_URL) {
    return next(request);
  }
  const token = inject(AuthService).accessToken();
  return next(token ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request);
};

export const errorInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const notifier = inject(Notifier);

  return next(request).pipe(
    retry({
      count: request.method === 'GET' ? RETRY_COUNT : 0,
      delay: (error: unknown, attempt) =>
        error instanceof HttpErrorResponse && TRANSIENT_STATUSES.has(error.status)
          ? timer(attempt * 500)
          : throwError(() => error),
    }),
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse) || !isApiRequest(request)) {
        return throwError(() => error);
      }
      if (error.status === 401 && request.url !== LOGIN_URL) {
        notifier.error('Session expired, please log in again');
        auth.logout('expired');
      } else if (!request.context.get(SKIP_ERROR_NOTIFICATION)) {
        notifier.error(errorMessage(error));
      }
      return throwError(() => error);
    }),
  );
};
