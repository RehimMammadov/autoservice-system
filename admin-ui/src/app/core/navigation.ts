import { Role } from './auth/auth.models';

export interface NavItem {
  path: string;
  label: string;
  icon: string;
  roles?: Role[];
}

export interface NavGroup {
  label: string;
  items: NavItem[];
}

export const NAV_GROUPS: NavGroup[] = [
  {
    label: 'Main',
    items: [{ path: '/home', label: 'Dashboard', icon: 'space_dashboard' }],
  },
  {
    label: 'Workshop',
    items: [
      { path: '/reception', label: 'Reception', icon: 'garage', roles: ['ADMIN', 'CASHIER'] },
      { path: '/diagnostics', label: 'Diagnostics', icon: 'build', roles: ['ADMIN', 'MECHANIC'] },
    ],
  },
  {
    label: 'Back office',
    items: [
      { path: '/warehouse', label: 'Warehouse', icon: 'inventory_2', roles: ['ADMIN', 'WAREHOUSE'] },
      { path: '/billing', label: 'Billing', icon: 'receipt_long', roles: ['ADMIN', 'CASHIER'] },
    ],
  },
];

export const NAV_ITEMS: NavItem[] = NAV_GROUPS.flatMap((group) => group.items);
