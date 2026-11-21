import { HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { errorMessage } from './problem';

describe('error messages', () => {
  it('explains the rate limit of the gateway', () => {
    expect(errorMessage(new HttpErrorResponse({ status: 429 }))).toBe(
      'Too many requests, wait a moment and try again.',
    );
    expect(
      errorMessage(new HttpErrorResponse({ status: 429, headers: new HttpHeaders({ 'Retry-After': '42' }) })),
    ).toBe('Too many requests, try again in 42 s.');
  });

  it('keeps the detail of a login block', () => {
    const error = new HttpErrorResponse({
      status: 429,
      error: { title: 'Too many login attempts', detail: 'Too many failed logins from this address, try again in 60 s' },
    });
    expect(errorMessage(error)).toBe('Too many failed logins from this address, try again in 60 s');
  });
});
