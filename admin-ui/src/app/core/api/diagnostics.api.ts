import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SKIP_ERROR_NOTIFICATION } from '../http/http-context';
import {
  CatalogPart,
  Fault,
  FaultPart,
  FaultRequest,
  Inspection,
  InspectionSummary,
  RepairStage,
  VisitWorks,
} from './models';

const quiet = () => ({ context: new HttpContext().set(SKIP_ERROR_NOTIFICATION, true) });

@Injectable({ providedIn: 'root' })
export class DiagnosticsApi {
  private readonly http = inject(HttpClient);

  inspections(): Observable<InspectionSummary[]> {
    return this.http.get<InspectionSummary[]>('/api/diagnostics/inspections');
  }

  inspection(id: number): Observable<Inspection> {
    return this.http.get<Inspection>(`/api/diagnostics/inspections/${id}`);
  }

  inspectionOfVisit(visitId: number): Observable<Inspection> {
    return this.http.get<Inspection>(`/api/diagnostics/visits/${visitId}/inspection`, quiet());
  }

  addFaultPart(inspectionId: number, faultId: number, part: FaultPart): Observable<Fault> {
    return this.http.post<Fault>(`/api/diagnostics/inspections/${inspectionId}/faults/${faultId}/parts`, part, quiet());
  }

  addFault(inspectionId: number, request: FaultRequest): Observable<Fault> {
    return this.http.post<Fault>(`/api/diagnostics/inspections/${inspectionId}/faults`, request, quiet());
  }

  removeFault(inspectionId: number, faultId: number): Observable<void> {
    return this.http.delete<void>(`/api/diagnostics/inspections/${inspectionId}/faults/${faultId}`);
  }

  complete(inspectionId: number): Observable<Inspection> {
    return this.http.post<Inspection>(`/api/diagnostics/inspections/${inspectionId}/complete`, {});
  }

  approve(visitId: number, decisions: { faultId: number; approved: boolean }[]): Observable<Inspection> {
    return this.http.post<Inspection>(`/api/diagnostics/visits/${visitId}/approval`, { decisions }, quiet());
  }

  changeRepairStatus(visitId: number, status: RepairStage): Observable<Inspection> {
    return this.http.patch<Inspection>(`/api/diagnostics/visits/${visitId}/status`, { status });
  }

  visitWorks(visitIds: number[]): Observable<VisitWorks[]> {
    return this.http.get<VisitWorks[]>('/api/diagnostics/visits/works', {
      params: { visitIds: visitIds.join(',') },
      ...quiet(),
    });
  }

  catalog(): Observable<CatalogPart[]> {
    return this.http.get<CatalogPart[]>('/api/parts', quiet());
  }
}
