export type Tone = 'success' | 'primary' | 'neutral';

export interface StatusView {
  label: string;
  tone: Tone;
}

const humanize = (value: string) =>
  value.charAt(0) + value.slice(1).toLowerCase().replaceAll('_', ' ');

const SUCCESS = new Set(['READY', 'RELEASED', 'REPAIRED', 'APPROVED', 'PAID', 'PREPAID', 'CLOSED']);
const PRIMARY = new Set(['IN_REPAIR', 'IN_PROGRESS', 'WAITING_INSPECTION', 'COMPLETED', 'INSPECTED']);

export function statusView(status: string): StatusView {
  const tone: Tone = SUCCESS.has(status) ? 'success' : PRIMARY.has(status) ? 'primary' : 'neutral';
  return { label: humanize(status), tone };
}

export function initials(name: string | null | undefined): string {
  if (!name) {
    return '?';
  }
  return name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0].toUpperCase())
    .join('');
}

const AVATAR_COLORS = ['#3aaef0', '#8b5cf6', '#f59e0b', '#10b981', '#ef6f6c', '#6366f1', '#14b8a6'];

export function avatarColor(seed: string | null | undefined): string {
  const text = seed ?? '';
  let hash = 0;
  for (const char of text) {
    hash = (hash * 31 + char.charCodeAt(0)) | 0;
  }
  return AVATAR_COLORS[Math.abs(hash) % AVATAR_COLORS.length];
}
