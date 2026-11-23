import { Role } from './auth/auth.models';

export interface NavItem {
  path: string;
  label: string;
  icon: string;
  roles?: Role[];
  counter?: 'partRequests';
  children?: NavItem[];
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
      {
        path: '/reception',
        label: 'Reception',
        icon: 'garage',
        roles: ['ADMIN', 'CASHIER'],
        children: [
          { path: '/reception/visits', label: 'Visits', icon: 'list_alt' },
          { path: '/reception/new', label: 'Register arrival', icon: 'add_circle', roles: ['ADMIN'] },
          { path: '/reception/cars', label: 'Cars', icon: 'directions_car' },
          { path: '/reception/clients', label: 'Clients', icon: 'groups', roles: ['ADMIN'] },
          { path: '/reception/notifications', label: 'Notifications', icon: 'notifications', roles: ['ADMIN'] },
        ],
      },
      {
        path: '/diagnostics',
        label: 'Diagnostics',
        icon: 'build',
        roles: ['ADMIN', 'MECHANIC'],
        children: [{ path: '/diagnostics/inspections', label: 'Inspections', icon: 'fact_check' }],
      },
    ],
  },
  {
    label: 'Back office',
    items: [
      {
        path: '/warehouse',
        label: 'Warehouse',
        icon: 'inventory_2',
        roles: ['ADMIN', 'WAREHOUSE'],
        children: [
          { path: '/warehouse/parts', label: 'Spare parts', icon: 'inventory_2' },
          { path: '/warehouse/orders', label: 'Supplier orders', icon: 'local_shipping' },
          { path: '/warehouse/requests', label: 'Part requests', icon: 'move_to_inbox', counter: 'partRequests' },
        ],
      },
      {
        path: '/billing',
        label: 'Billing',
        icon: 'receipt_long',
        roles: ['ADMIN', 'CASHIER'],
        children: [
          { path: '/billing/invoices', label: 'Invoices', icon: 'receipt_long' },
          { path: '/billing/estimates', label: 'Estimates', icon: 'request_quote' },
          { path: '/billing/reports', label: 'Reports', icon: 'insights' },
        ],
      },
    ],
  },
];

export const NAV_ITEMS: NavItem[] = NAV_GROUPS.flatMap((group) => group.items);

export interface NavMatch {
  group: NavGroup;
  item: NavItem;
}

export function findNavMatch(url: string): NavMatch | null {
  const path = url.split(/[?#]/)[0];
  for (const group of NAV_GROUPS) {
    for (const item of group.items) {
      if (path === item.path || path.startsWith(item.path + '/')) {
        return { group, item };
      }
    }
  }
  return null;
}
