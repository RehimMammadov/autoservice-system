import { BillingDocument } from '../../core/api/models';
import { prepaymentLeft } from './documents/documents';
import { isoDate, presetRange } from './reports/reports';

describe('billing helpers', () => {
  it('builds report periods from presets', () => {
    const today = new Date(2026, 10, 10, 15, 30);

    expect(isoDate(today)).toBe('2026-11-10');
    expect(presetRange('7', today)).toEqual({ from: '2026-11-04', to: '2026-11-10' });
    expect(presetRange('30', today)).toEqual({ from: '2026-10-12', to: '2026-11-10' });
    expect(presetRange('month', today)).toEqual({ from: '2026-11-01', to: '2026-11-10' });
  });

  it('calculates what is left of the prepayment', () => {
    const estimate = { prepaymentRequired: 162.5, prepaidAmount: 100 } as BillingDocument;

    expect(prepaymentLeft(estimate)).toBe(62.5);
    expect(prepaymentLeft({ ...estimate, prepaidAmount: 200 })).toBe(0);
  });
});
