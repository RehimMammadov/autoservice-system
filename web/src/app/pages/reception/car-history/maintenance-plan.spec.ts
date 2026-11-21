import { MaintenanceItem } from '../../../core/api/models';
import { lastDoneRecords } from '../arrival/arrival';
import { maintenanceView, suggestedItems } from './maintenance-plan';

function item(status: MaintenanceItem['status']): MaintenanceItem {
  return {
    item: 'ANTIFREEZE',
    title: 'Antifreeze',
    workCode: 'COOLANT_CHANGE',
    status,
    source: null,
    lastMileage: null,
    lastDate: null,
    lastVisitId: null,
    intervalKm: 30000,
    nextMileage: null,
    nextDate: null,
    remainingKm: null,
    reason: null,
    note: null,
  };
}

describe('maintenanceView', () => {
  it('maps every status to a label and tone', () => {
    expect(maintenanceView('DUE')).toEqual({ label: 'Due', tone: 'danger', icon: 'error' });
    expect(maintenanceView('DUE_SOON').tone).toBe('warning');
    expect(maintenanceView('NO_DATA').label).toBe('No data');
    expect(maintenanceView('OK').tone).toBe('success');
  });

  it('suggests everything that is not OK', () => {
    const items = [item('OK'), item('DUE'), item('NO_DATA')];
    expect(suggestedItems(items).map((row) => row.status)).toEqual(['DUE', 'NO_DATA']);
  });
});

describe('lastDoneRecords', () => {
  it('keeps only filled values of the allowed items', () => {
    const records = lastDoneRecords(
      { ENGINE_OIL: 95000, ANTIFREEZE: null, BRAKE_FLUID: 60000 },
      ['ENGINE_OIL', 'ANTIFREEZE'],
    );
    expect(records).toEqual([{ item: 'ENGINE_OIL', mileage: 95000 }]);
  });
});
