import { BillingDocument, ClientSummary } from '../../../core/api/models';
import { approvalMark, invoiceTotals } from './client';
import { matchesClient } from './clients';

describe('client search', () => {
  const client = {
    id: 1,
    fullName: 'Nigar Aliyeva',
    phone: '+994501234567',
    email: 'nigar@example.com',
    createdAt: '2026-11-01T10:00:00Z',
    cars: [{ id: 3, plateNumber: '90-PG-911', brand: 'Porsche', model: 'Panamera GTS' }],
    visits: 2,
    lastVisitAt: '2026-11-10T09:00:00Z',
  } as ClientSummary;

  it('matches name, phone, email, plate and car', () => {
    expect(matchesClient(client, '')).toBe(true);
    expect(matchesClient(client, 'nigar')).toBe(true);
    expect(matchesClient(client, '50 123')).toBe(true);
    expect(matchesClient(client, 'example.com')).toBe(true);
    expect(matchesClient(client, '90pg')).toBe(true);
    expect(matchesClient(client, 'porsche panamera')).toBe(true);
  });

  it('does not match other values', () => {
    expect(matchesClient(client, 'golf')).toBe(false);
    expect(matchesClient({ ...client, email: null }, 'nigar@')).toBe(false);
  });
});

describe('client invoices', () => {
  it('sums total, paid and due', () => {
    const invoices = [
      { total: 120.5, paidAmount: 120.5, amountDue: 0, currency: 'AZN' },
      { total: 80.25, paidAmount: 30, amountDue: 50.25, currency: 'AZN' },
    ] as BillingDocument[];
    expect(invoiceTotals(invoices)).toEqual({ total: 200.75, paid: 150.5, due: 50.25, currency: 'AZN' });
    expect(invoiceTotals([])).toEqual({ total: 0, paid: 0, due: 0, currency: 'AZN' });
  });

  it('marks approved, rejected and pending faults', () => {
    expect(approvalMark('APPROVED').icon).toBe('check_circle');
    expect(approvalMark('REJECTED').icon).toBe('cancel');
    expect(approvalMark('PENDING').tone).toBe('warning');
  });
});
