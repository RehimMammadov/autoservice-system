import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SKIP_ERROR_NOTIFICATION } from '../http/http-context';
import {
  Car,
  CarHistory,
  Client,
  CreateVisitRequest,
  ServiceWork,
  VisitDetails,
  VisitStatus,
} from './models';

const quiet = () => ({ context: new HttpContext().set(SKIP_ERROR_NOTIFICATION, true) });

@Injectable({ providedIn: 'root' })
export class ReceptionApi {
  private readonly http = inject(HttpClient);

  visits(status?: VisitStatus): Observable<VisitDetails[]> {
    const params = status ? new HttpParams().set('status', status) : undefined;
    return this.http.get<VisitDetails[]>('/api/reception/visits', { params });
  }

  visit(id: number): Observable<VisitDetails> {
    return this.http.get<VisitDetails>(`/api/reception/visits/${id}`);
  }

  registerArrival(request: CreateVisitRequest): Observable<VisitDetails> {
    return this.http.post<VisitDetails>('/api/reception/visits', request, quiet());
  }

  cancel(id: number, reason: string): Observable<VisitDetails> {
    return this.http.post<VisitDetails>(`/api/reception/visits/${id}/cancel`, { reason });
  }

  release(id: number): Observable<VisitDetails> {
    return this.http.post<VisitDetails>(`/api/reception/visits/${id}/release`, {});
  }

  searchCars(plate: string): Observable<Car[]> {
    return this.http.get<Car[]>('/api/reception/cars', {
      params: new HttpParams().set('plate', plate),
      ...quiet(),
    });
  }

  carHistory(plate: string): Observable<CarHistory> {
    return this.http.get<CarHistory>(`/api/reception/cars/${encodeURIComponent(plate)}/history`, quiet());
  }

  serviceWorks(): Observable<ServiceWork[]> {
    return this.http.get<ServiceWork[]>('/api/reception/service-works', quiet());
  }

  client(id: number): Observable<Client> {
    return this.http.get<Client>(`/api/reception/clients/${id}`, quiet());
  }
}
