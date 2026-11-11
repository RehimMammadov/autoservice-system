import { StockPart } from '../../../core/api/models';
import { brandOf, normalizePhone } from './arrival';

describe('arrival helpers', () => {
  it('adds the Azerbaijan code to a local number', () => {
    expect(normalizePhone('5')).toBe('+9945');
    expect(normalizePhone('7')).toBe('+9947');
    expect(normalizePhone('501234567')).toBe('+994501234567');
    expect(normalizePhone('050 123 45 67')).toBe('+994501234567');
  });

  it('keeps a number that starts with plus as typed', () => {
    expect(normalizePhone('+')).toBe('+');
    expect(normalizePhone('+7 916 123 45 67')).toBe('+79161234567');
    expect(normalizePhone('+18')).toBe('+18');
    expect(normalizePhone('+994501234567')).toBe('+994501234567');
    expect(normalizePhone('')).toBe('');
  });

  it('groups products without a brand together', () => {
    expect(brandOf({ brand: 'Castrol' } as StockPart)).toBe('Castrol');
    expect(brandOf({ brand: null } as StockPart)).toBe('No brand');
  });
});
