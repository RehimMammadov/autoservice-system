import { VisitDetails, VisitWork } from '../../../core/api/models';
import { oilChanges } from './oil-book';

function oilWork(withFilter: boolean): VisitWork {
  return {
    code: 'OIL_CHANGE',
    title: 'Engine oil and filter change',
    category: 'ENGINE',
    laborHours: 0.5,
    parts: [
      { category: 'ENGINE_OIL', partNumber: 'OIL-1', partName: 'Motul 8100 X-clean 5W-30, 5L', quantity: 1 },
      ...(withFilter ? [{ category: 'OIL_FILTER', partNumber: 'FLT-1', partName: 'Oil filter (Mann)', quantity: 1 }] : []),
    ],
  };
}

function visit(id: number, status: VisitDetails['status'], mileage: number, day: number, works: VisitWork[]): VisitDetails {
  return {
    id,
    status,
    mileage,
    arrivedAt: `2026-0${day}-01T10:00:00Z`,
    releasedAt: null,
    works,
  } as unknown as VisitDetails;
}

describe('oil service book', () => {
  it('lists done oil changes newest first with filter and interval', () => {
    const changes = oilChanges([
      visit(3, 'READY', 165000, 9, [oilWork(false)]),
      visit(1, 'RELEASED', 150000, 1, [oilWork(true)]),
      visit(2, 'RELEASED', 157500, 5, [oilWork(true)]),
    ]);
    expect(changes.map((change) => change.visitId)).toEqual([3, 2, 1]);
    expect(changes.map((change) => change.interval)).toEqual([7500, 7500, null]);
    expect(changes[0].filter).toBeNull();
    expect(changes[1].filter).toBe('Oil filter (Mann)');
    expect(changes[0].oil).toBe('Motul 8100 X-clean 5W-30, 5L');
  });

  it('skips visits that are not done and other works', () => {
    const changes = oilChanges([
      visit(4, 'IN_REPAIR', 170000, 9, [oilWork(true)]),
      visit(5, 'CANCELLED', 170000, 9, [oilWork(true)]),
      visit(6, 'RELEASED', 170000, 9, [{ ...oilWork(true), code: 'AIR_FILTER' }]),
    ]);
    expect(changes).toEqual([]);
  });
});
