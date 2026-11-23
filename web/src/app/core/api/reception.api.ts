import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SKIP_ERROR_NOTIFICATION } from '../http/http-context';
import {
  Car,
  CarHistory,
  CarMaintenance,
  CarSummary,
  Client,
  ClientHistory,
  ClientSummary,
  CreateVisitRequest,
  MaintenanceRecord,
  ReminderRun,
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

  carByVin(vin: string): Observable<Car> {
    return this.http.get<Car>(`/api/reception/cars/vin/${encodeURIComponent(vin)}`, quiet());
  }

  carsOverview(): Observable<CarSummary[]> {
    return this.http.get<CarSummary[]>('/api/reception/cars/overview');
  }

  carMaintenance(plate: string, mileage?: number | null): Observable<CarMaintenance> {
    const params = mileage != null ? new HttpParams().set('mileage', mileage) : undefined;
    return this.http.get<CarMaintenance>(`/api/reception/cars/${encodeURIComponent(plate)}/maintenance`, {
      params,
      ...quiet(),
    });
  }

  updateMaintenance(
    plate: string,
    request: { oilIntervalKm: number; records: MaintenanceRecord[] },
  ): Observable<CarMaintenance> {
    return this.http.put<CarMaintenance>(`/api/reception/cars/${encodeURIComponent(plate)}/maintenance`, request);
  }

  historyPdf(plate: string): Observable<Blob> {
    return this.http.get(`/api/reception/cars/${encodeURIComponent(plate)}/history/pdf`, { responseType: 'blob' });
  }

  runReminders(): Observable<ReminderRun> {
    return this.http.post<ReminderRun>('/api/reception/maintenance/reminders/run', {});
  }

  carHistory(plate: string): Observable<CarHistory> {
    return this.http.get<CarHistory>(`/api/reception/cars/${encodeURIComponent(plate)}/history`, quiet());
  }

  serviceWorks(): Observable<ServiceWork[]> {
    return this.http.get<ServiceWork[]>('/api/reception/service-works', quiet());
  }

  clientsOverview(): Observable<ClientSummary[]> {
    return this.http.get<ClientSummary[]>('/api/reception/clients/overview');
  }

  clientHistory(id: number): Observable<ClientHistory> {
    return this.http.get<ClientHistory>(`/api/reception/clients/${id}/history`);
  }

  updateClient(id: number, client: { fullName: string; phone: string; email: string | null }): Observable<Client> {
    return this.http.put<Client>(`/api/reception/clients/${id}`, client, quiet());
  }

  client(id: number): Observable<Client> {
    return this.http.get<Client>(`/api/reception/clients/${id}`, quiet());
  }
}
