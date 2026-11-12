import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SKIP_ERROR_NOTIFICATION } from '../http/http-context';
import { ClientNotification } from './models';

export const MAILPIT_URL = 'http://localhost:8025';

@Injectable({ providedIn: 'root' })
export class NotificationsApi {
  private readonly http = inject(HttpClient);

  notifications(visitId?: number | null): Observable<ClientNotification[]> {
    const params = visitId ? new HttpParams().set('visitId', visitId) : undefined;
    return this.http.get<ClientNotification[]>('/api/notifications', { params });
  }

  retry(id: number): Observable<ClientNotification> {
    return this.http.post<ClientNotification>(`/api/notifications/${id}/retry`, {}, {
      context: new HttpContext().set(SKIP_ERROR_NOTIFICATION, true),
    });
  }
}
