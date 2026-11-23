import { BillingDocument } from '../../core/api/models';
import { bonusPreview, bonusesFor, canChangeBonus } from './bonus';

function invoice(changes: Partial<BillingDocument> = {}): BillingDocument {
  return {
    id: 1,
    kind: 'INVOICE',
    number: 'INV-000001',
    visitId: 1,
    status: 'UNPAID',
    client: { id: 7, name: 'Leyla Aliyeva', phone: '+994501112233', visits: 3 },
    car: { plateNumber: '10-AA-100', model: 'Toyota Camry' },
    subtotal: 840,
    discountPercent: 0,
    discountAmount: 0,
    bonusPointsSpent: 0,
    bonusPointsEarned: null,
    warrantyAmount: 0,
    total: 840,
    prepaymentRequired: 0,
    prepaidAmount: 0,
    paidAmount: 0,
    amountDue: 840,
    refundDue: 0,
    currency: 'AZN',
    issuedAt: '2026-11-22T10:00:00Z',
    paidAt: null,
    ...changes,
  };
}

describe('bonus discount', () => {
  it('previews the discount, the new total and what is left to pay after the prepayment', () => {
    expect(bonusPreview(invoice(), 10)).toEqual({ discount: 84, total: 756, due: 756 });
    expect(bonusPreview(invoice({ prepaidAmount: 300 }), 5)).toEqual({
      discount: 42,
      total: 798,
      due: 498,
    });
    expect(bonusPreview(invoice({ subtotal: 100, prepaidAmount: 300 }), 15).due).toBe(0);
  });

  it('can be changed only on an unpaid invoice of a known client before the first payment', () => {
    expect(canChangeBonus(invoice())).toBe(true);
    expect(
      canChangeBonus(invoice({ prepaidAmount: 200, paidAmount: 200, status: 'PARTIALLY_PAID' })),
    ).toBe(true);
    expect(canChangeBonus(invoice({ paidAmount: 100, status: 'PARTIALLY_PAID' }))).toBe(false);
    expect(canChangeBonus(invoice({ status: 'PAID', paidAmount: 840 }))).toBe(false);
    expect(
      canChangeBonus(invoice({ client: { id: null, name: 'Walk-in', phone: '', visits: null } })),
    ).toBe(false);
    expect(canChangeBonus(invoice({ kind: 'ESTIMATE' }))).toBe(false);
  });

  it('gives one bonus for every whole manat paid', () => {
    expect(bonusesFor(756.99)).toBe(756);
    expect(bonusesFor(0.5)).toBe(0);
    expect(bonusesFor(1000)).toBe(1000);
  });
});
