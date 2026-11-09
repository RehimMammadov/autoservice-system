import { Routes } from '@angular/router';
import { authGuard, guestGuard, roleGuard } from './core/auth/auth.guards';
import { Role } from './core/auth/auth.models';

const section = (
  path: string,
  roles: Role[],
  title: string,
  icon: string,
  description: string,
  probeUrl: string,
  probeLabel: string,
) => ({
  path,
  title: `${title} | AutoService`,
  canActivate: [roleGuard],
  data: { roles, title, icon, description, probeUrl, probeLabel },
  loadComponent: () => import('./pages/section/section').then((m) => m.SectionPage),
});

export const routes: Routes = [
  {
    path: 'login',
    title: 'Sign in | AutoService',
    canActivate: [guestGuard],
    loadComponent: () => import('./pages/login/login').then((m) => m.LoginPage),
  },
  {
    path: '',
    canActivate: [authGuard],
    canActivateChild: [authGuard],
    loadComponent: () => import('./layout/shell/shell').then((m) => m.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'home' },
      {
        path: 'home',
        title: 'Dashboard | AutoService',
        data: { title: 'Dashboard' },
        loadComponent: () => import('./pages/home/home').then((m) => m.HomePage),
      },
      section(
        'reception',
        ['ADMIN', 'CASHIER'],
        'Reception',
        'garage',
        'Car arrivals, visits, service bays and the waiting queue',
        '/api/reception/visits',
        'Visits registered',
      ),
      section(
        'diagnostics',
        ['ADMIN', 'MECHANIC'],
        'Diagnostics',
        'build',
        'Inspections, faults, client approval and repair status',
        '/api/diagnostics/inspections',
        'Inspections',
      ),
      section(
        'warehouse',
        ['ADMIN', 'WAREHOUSE'],
        'Warehouse',
        'inventory_2',
        'Spare parts stock, reservations, suppliers and orders',
        '/api/parts/low-stock',
        'Parts below minimum stock',
      ),
      section(
        'billing',
        ['ADMIN', 'CASHIER'],
        'Billing',
        'receipt_long',
        'Estimates, invoices, payments and PDF documents',
        '/api/billing/invoices',
        'Invoices issued',
      ),
      {
        path: 'forbidden',
        title: 'No access | AutoService',
        data: { title: 'No access' },
        loadComponent: () => import('./pages/forbidden/forbidden').then((m) => m.ForbiddenPage),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
