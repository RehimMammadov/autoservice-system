import { ClientNotification } from '../../../core/api/models';
import { matchesNotification } from './notifications';

describe('notification search', () => {
  const notification = {
    visitId: 12,
    plateNumber: '77-SV-021',
    recipient: 'nigar@example.com',
    subject: 'Volkswagen Golf 77-SV-021 is ready',
    type: 'CAR_READY',
  } as ClientNotification;

  it('matches visit, plate, recipient, subject and type', () => {
    expect(matchesNotification(notification, '')).toBe(true);
    expect(matchesNotification(notification, '#12')).toBe(true);
    expect(matchesNotification(notification, '77-sv')).toBe(true);
    expect(matchesNotification(notification, 'nigar@')).toBe(true);
    expect(matchesNotification(notification, 'is ready')).toBe(true);
    expect(matchesNotification(notification, 'car_ready')).toBe(true);
  });

  it('does not match other values', () => {
    expect(matchesNotification(notification, 'porsche')).toBe(false);
    expect(matchesNotification({ ...notification, plateNumber: null, recipient: null }, 'nigar')).toBe(false);
  });
});
