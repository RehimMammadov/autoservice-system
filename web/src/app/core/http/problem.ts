import { HttpErrorResponse } from '@angular/common/http';

export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  correlationId?: string;
  errors?: Record<string, string>;
}

export function problemOf(error: HttpErrorResponse): ProblemDetail | null {
  const body = error.error;
  return body && typeof body === 'object' && ('detail' in body || 'title' in body)
    ? (body as ProblemDetail)
    : null;
}

export function errorMessage(error: HttpErrorResponse): string {
  if (error.status === 0) {
    return 'Server is not reachable. Check that the API gateway is running.';
  }
  const problem = problemOf(error);
  if (error.status === 429 && !problem?.detail) {
    const wait = error.headers?.get('Retry-After');
    return wait
      ? `Too many requests, try again in ${wait} s.`
      : 'Too many requests, wait a moment and try again.';
  }
  if (problem?.errors && Object.keys(problem.errors).length > 0) {
    return Object.entries(problem.errors)
      .map(([field, message]) => `${field}: ${message}`)
      .join('; ');
  }
  return problem?.detail ?? problem?.title ?? `${error.status} ${error.statusText}`;
}
