import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SKIP_ERROR_NOTIFICATION } from '../http/http-context';
import { BillingDocument, BillingReport, PaymentMethod } from './models';

const quiet = () => ({ context: new HttpContext().set(SKIP_ERROR_NOTIFICATION, true) });

export type DocumentKind = 'estimates' | 'invoices';

@Injectable({ providedIn: 'root' })
export class BillingApi {
  private readonly http = inject(HttpClient);

  invoices(): Observable<BillingDocument[]> {
    return this.http.get<BillingDocument[]>('/api/billing/invoices');
  }

  clientInvoices(clientId: number): Observable<BillingDocument[]> {
    return this.http.get<BillingDocument[]>('/api/billing/invoices', {
      params: new HttpParams().set('clientId', clientId),
    });
  }

  estimates(): Observable<BillingDocument[]> {
    return this.http.get<BillingDocument[]>('/api/billing/estimates');
  }

  pay(invoiceId: number, amount: number, method: PaymentMethod): Observable<BillingDocument> {
    return this.http.post<BillingDocument>(`/api/billing/invoices/${invoiceId}/pay`, { amount, method }, quiet());
  }

  prepay(visitId: number, amount: number, method: PaymentMethod): Observable<BillingDocument> {
    return this.http.post<BillingDocument>(`/api/billing/estimates/${visitId}/prepay`, { amount, method }, quiet());
  }

  pdf(kind: DocumentKind, visitId: number): Observable<Blob> {
    return this.http.get(`/api/billing/${kind}/${visitId}/pdf`, { responseType: 'blob' });
  }

  report(from: string, to: string): Observable<BillingReport> {
    return this.http.get<BillingReport>('/api/billing/reports', {
      params: new HttpParams().set('from', from).set('to', to),
    });
  }
}
