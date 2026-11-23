import { Car, StockPart } from '../../../core/api/models';
import { brandOf, normalizePhone, plateChanges } from './arrival';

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

describe('plate changes at reception', () => {
  const audi = { plateNumber: '99-FS-744', vin: 'WAUZZZ8K9AA744744', brand: 'Audi', model: 'A4' } as Car;
  const bmw = { plateNumber: '90-BM-505', vin: 'WBAKS410X00C12345', brand: 'BMW', model: 'X5' } as Car;

  it('says nothing for the same car or an unfinished VIN', () => {
    expect(plateChanges('99-FS-744', audi.vin, audi, audi)).toEqual([]);
    expect(plateChanges('99-FS-744', 'WAUZZ', audi, null)).toEqual([]);
    expect(plateChanges('10-NW-001', 'JTDBR32E720220022', null, null)).toEqual([]);
  });

  it('warns that the plate moves to a new car', () => {
    const notes = plateChanges('99-FS-744', 'JTDBR32E720220022', audi, null);
    expect(notes).toHaveLength(1);
    expect(notes[0]).toContain('Plate 99-FS-744 is now on Audi A4');
  });

  it('warns that a known car gets a new plate', () => {
    const notes = plateChanges('10-NW-001', audi.vin, null, audi);
    expect(notes).toEqual([
      'This VIN is Audi A4 with plate 99-FS-744. The plate changes to 10-NW-001, all its history is kept.',
    ]);
  });

  it('warns about both when the plate of one car goes to another known car', () => {
    expect(plateChanges('99-FS-744', bmw.vin, audi, bmw)).toHaveLength(2);
  });
});
