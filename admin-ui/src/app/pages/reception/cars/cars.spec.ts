import { CarSummary } from '../../../core/api/models';
import { isInService, matchesCar } from './cars';

describe('cars list', () => {
  const summary = {
    car: {
      id: 3,
      plateNumber: '99-FS-744',
      vin: 'WAUZZZ8K9AA744744',
      brand: 'Audi',
      model: 'A4',
      ownerName: 'Musa Mammadov',
    },
    ownerPhone: '+994557440744',
    visits: 2,
    lastVisitAt: '2026-11-12T10:00:00Z',
    lastVisitStatus: 'READY',
  } as CarSummary;

  it('matches plate, vin, car, owner and phone', () => {
    expect(matchesCar(summary, '')).toBe(true);
    expect(matchesCar(summary, '99fs')).toBe(true);
    expect(matchesCar(summary, 'wauzzz8k')).toBe(true);
    expect(matchesCar(summary, 'audi a4')).toBe(true);
    expect(matchesCar(summary, 'musa')).toBe(true);
    expect(matchesCar(summary, '55 744')).toBe(true);
    expect(matchesCar(summary, 'porsche')).toBe(false);
  });

  it('treats only open visits as in service', () => {
    expect(isInService(summary)).toBe(true);
    expect(isInService({ ...summary, lastVisitStatus: 'RELEASED' })).toBe(false);
    expect(isInService({ ...summary, lastVisitStatus: 'CANCELLED' })).toBe(false);
    expect(isInService({ ...summary, lastVisitStatus: null })).toBe(false);
  });
});
