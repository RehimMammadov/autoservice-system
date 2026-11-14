import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SKIP_ERROR_NOTIFICATION } from '../http/http-context';
import { ClientNotification, StaffInbox } from './models';

export const MAILPIT_URL = 'http://localhost:8025';

@Injectable({ providedIn: 'root' })
export class NotificationsApi {
  private readonly http = inject(HttpClient);

  notifications(visitId?: number | null): Observable<ClientNotification[]> {
    const params = visitId ? new HttpParams().set('visitId', visitId) : undefined;
    return this.http.get<ClientNotification[]>('/api/notifications', { params });
  }

  clientNotifications(clientId: number): Observable<ClientNotification[]> {
    return this.http.get<ClientNotification[]>('/api/notifications', {
      params: new HttpParams().set('clientId', clientId),
      context: new HttpContext().set(SKIP_ERROR_NOTIFICATION, true),
    });
  }

  retry(id: number): Observable<ClientNotification> {
    return this.http.post<ClientNotification>(`/api/notifications/${id}/retry`, {}, {
      context: new HttpContext().set(SKIP_ERROR_NOTIFICATION, true),
    });
  }

  staffInbox(): Observable<StaffInbox> {
    return this.http.get<StaffInbox>('/api/notifications/staff', {
      context: new HttpContext().set(SKIP_ERROR_NOTIFICATION, true),
    });
  }

  markStaffRead(): Observable<StaffInbox> {
    return this.http.post<StaffInbox>('/api/notifications/staff/read', {}, {
      context: new HttpContext().set(SKIP_ERROR_NOTIFICATION, true),
    });
  }
}
