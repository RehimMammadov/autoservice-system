import { StaffNotification } from '../../core/api/models';
import { freshItems, timeAgo } from './notification-bell';

describe('notification bell', () => {
  const now = Date.parse('2026-11-13T12:00:00Z');

  it('shows how long ago a notification came', () => {
    expect(timeAgo('2026-11-13T11:59:40Z', now)).toBe('just now');
    expect(timeAgo('2026-11-13T11:45:00Z', now)).toBe('15 min ago');
    expect(timeAgo('2026-11-13T09:00:00Z', now)).toBe('3 h ago');
    expect(timeAgo('2026-11-11T12:00:00Z', now)).toBe('2 d ago');
  });

  it('pops up only unread notifications that came after the last refresh', () => {
    const items = [
      { id: 7, unread: true },
      { id: 6, unread: true },
      { id: 5, unread: false },
    ] as StaffNotification[];
    expect(freshItems(items, null)).toEqual([]);
    expect(freshItems(items, 5).map((item) => item.id)).toEqual([7, 6]);
    expect(freshItems(items, 7)).toEqual([]);
  });
});
