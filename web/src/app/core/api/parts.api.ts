import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SKIP_ERROR_NOTIFICATION } from '../http/http-context';
import {
  PartCategory,
  NewPartOrderRequest,
  NewPartRequest,
  PartRequest,
  PartRequestCounts,
  PartRequestStatus,
  PartGroupInfo,
  SparePartRequest,
  StockPart,
  Supplier,
  SupplierOffer,
  SupplierOrder,
} from './models';

const quiet = () => ({ context: new HttpContext().set(SKIP_ERROR_NOTIFICATION, true) });

@Injectable({ providedIn: 'root' })
export class PartsApi {
  private readonly http = inject(HttpClient);

  parts(): Observable<StockPart[]> {
    return this.http.get<StockPart[]>('/api/parts');
  }

  byCategory(category: PartCategory): Observable<StockPart[]> {
    return this.http.get<StockPart[]>('/api/parts', {
      params: new HttpParams().set('category', category),
      ...quiet(),
    });
  }

  categories(): Observable<PartGroupInfo[]> {
    return this.http.get<PartGroupInfo[]>('/api/parts/categories', quiet());
  }

  suppliers(): Observable<Supplier[]> {
    return this.http.get<Supplier[]>('/api/parts/suppliers', quiet());
  }

  create(request: SparePartRequest): Observable<StockPart> {
    return this.http.post<StockPart>('/api/parts', request, quiet());
  }

  update(id: number, request: SparePartRequest): Observable<StockPart> {
    return this.http.put<StockPart>(`/api/parts/${id}`, request, quiet());
  }

  changeStock(id: number, delta: number): Observable<StockPart> {
    return this.http.patch<StockPart>(`/api/parts/${id}/stock`, { delta }, quiet());
  }

  offers(id: number): Observable<SupplierOffer[]> {
    return this.http.get<SupplierOffer[]>(`/api/parts/${id}/suppliers`, quiet());
  }

  analogs(id: number): Observable<StockPart[]> {
    return this.http.get<StockPart[]>(`/api/parts/${id}/analogs`, quiet());
  }

  orders(): Observable<SupplierOrder[]> {
    return this.http.get<SupplierOrder[]>('/api/parts/supplier-orders');
  }

  createOrder(
    partId: number,
    quantity: number,
    supplierId: number | null,
    unitPrice: number | null = null,
  ): Observable<SupplierOrder> {
    return this.http.post<SupplierOrder>(
      '/api/parts/supplier-orders',
      { partId, quantity, supplierId, unitPrice },
      quiet(),
    );
  }

  orderNewPart(request: NewPartOrderRequest): Observable<SupplierOrder> {
    return this.http.post<SupplierOrder>('/api/parts/supplier-orders/new-part', request, quiet());
  }

  partRequests(status?: PartRequestStatus | null, visitId?: number | null): Observable<PartRequest[]> {
    let params = new HttpParams();
    if (status) {
      params = params.set('status', status);
    }
    if (visitId) {
      params = params.set('visitId', visitId);
    }
    return this.http.get<PartRequest[]>('/api/parts/requests', { params, ...quiet() });
  }

  partRequestCounts(): Observable<PartRequestCounts> {
    return this.http.get<PartRequestCounts>('/api/parts/requests/counts', quiet());
  }

  requestPart(request: NewPartRequest): Observable<PartRequest> {
    return this.http.post<PartRequest>('/api/parts/requests', request, quiet());
  }

  linkPartRequestOrder(id: number, supplierOrderId: number): Observable<PartRequest> {
    return this.http.post<PartRequest>(`/api/parts/requests/${id}/order`, { supplierOrderId }, quiet());
  }

  receivePartRequest(id: number): Observable<PartRequest> {
    return this.http.post<PartRequest>(`/api/parts/requests/${id}/receive`, {}, quiet());
  }

  issuePartRequest(id: number): Observable<PartRequest> {
    return this.http.post<PartRequest>(`/api/parts/requests/${id}/issue`, {}, quiet());
  }

  rejectPartRequest(id: number, reason: string): Observable<PartRequest> {
    return this.http.post<PartRequest>(`/api/parts/requests/${id}/reject`, { reason }, quiet());
  }

  removePartRequest(id: number): Observable<void> {
    return this.http.delete<void>(`/api/parts/requests/${id}`, quiet());
  }

  deliver(id: number): Observable<SupplierOrder> {
    return this.http.post<SupplierOrder>(`/api/parts/supplier-orders/${id}/deliver`, {});
  }

  cancel(id: number): Observable<SupplierOrder> {
    return this.http.post<SupplierOrder>(`/api/parts/supplier-orders/${id}/cancel`, {});
  }
}
