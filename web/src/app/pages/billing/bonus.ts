import { BillingDocument } from '../../core/api/models';

export interface BonusPreview {
  discount: number;
  total: number;
  due: number;
}

function round(value: number): number {
  return Math.round(value * 100) / 100;
}

export function canChangeBonus(document: BillingDocument): boolean {
  return (
    document.kind === 'INVOICE' &&
    document.status !== 'PAID' &&
    document.client.id !== null &&
    document.paidAmount <= document.prepaidAmount + 0.001
  );
}

export function bonusPreview(document: BillingDocument, percent: number): BonusPreview {
  const discount = round((document.subtotal * percent) / 100);
  const total = round(document.subtotal - discount);
  return { discount, total, due: Math.max(0, round(total - document.prepaidAmount)) };
}

export function bonusesFor(amount: number): number {
  return Math.max(0, Math.floor(amount + 0.000001));
}
