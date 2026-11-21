import { formatDuration, tilesPerRow } from '../../pages/home/live-board/live-board';
import { socketUrl } from './live-board.service';

describe('live board helpers', () => {
  it('builds the websocket url with the token as a query parameter', () => {
    expect(socketUrl('a.b.c', { protocol: 'http:', host: 'localhost:4200' })).toBe(
      'ws://localhost:4200/ws?access_token=a.b.c',
    );
    expect(socketUrl('a+b', { protocol: 'https:', host: 'autoservice.local' })).toBe(
      'wss://autoservice.local/ws?access_token=a%2Bb',
    );
  });

  it('splits bays into equal full rows', () => {
    expect(tilesPerRow(12, 1540)).toBe(4);
    expect(tilesPerRow(12, 1000)).toBe(3);
    expect(tilesPerRow(13, 1540)).toBe(5);
    expect(tilesPerRow(12, 320)).toBe(2);
    expect(tilesPerRow(0, 1500)).toBe(1);
  });

  it('formats how long a bay is occupied', () => {
    const now = Date.parse('2026-11-10T12:00:00Z');

    expect(formatDuration('2026-11-10T11:35:00Z', now)).toBe('25 min');
    expect(formatDuration('2026-11-10T09:45:00Z', now)).toBe('2h 15m');
    expect(formatDuration('2026-11-08T07:00:00Z', now)).toBe('2d 5h');
  });
});
