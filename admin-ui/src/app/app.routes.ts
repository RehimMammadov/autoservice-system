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
      {
        path: 'reception',
        canActivate: [roleGuard],
        data: { roles: ['ADMIN', 'CASHIER'] satisfies Role[] },
        children: [
          { path: '', pathMatch: 'full', redirectTo: 'visits' },
          {
            path: 'visits',
            title: 'Visits | AutoService',
            data: { title: 'Visits' },
            loadComponent: () => import('./pages/reception/visits/visits').then((m) => m.VisitsPage),
          },
          {
            path: 'new',
            title: 'Register arrival | AutoService',
            canActivate: [roleGuard],
            data: { title: 'Register arrival', roles: ['ADMIN'] satisfies Role[] },
            loadComponent: () => import('./pages/reception/arrival/arrival').then((m) => m.ArrivalPage),
          },
          {
            path: 'cars',
            title: 'Car history | AutoService',
            data: { title: 'Car history' },
            loadComponent: () =>
              import('./pages/reception/car-history/car-history').then((m) => m.CarHistoryPage),
          },
          {
            path: 'cars/:plate',
            title: 'Car history | AutoService',
            data: { title: 'Car history' },
            loadComponent: () =>
              import('./pages/reception/car-history/car-history').then((m) => m.CarHistoryPage),
          },
        ],
      },
      {
        path: 'diagnostics',
        canActivate: [roleGuard],
        data: { roles: ['ADMIN', 'MECHANIC'] satisfies Role[] },
        children: [
          { path: '', pathMatch: 'full', redirectTo: 'inspections' },
          {
            path: 'inspections',
            title: 'Inspections | AutoService',
            data: { title: 'Inspections' },
            loadComponent: () =>
              import('./pages/diagnostics/inspections/inspections').then((m) => m.InspectionsPage),
          },
          {
            path: 'inspections/:id',
            title: 'Inspection | AutoService',
            data: { title: 'Inspection' },
            loadComponent: () =>
              import('./pages/diagnostics/inspection/inspection').then((m) => m.InspectionPage),
          },
          {
            path: 'visits/:visitId',
            title: 'Inspection | AutoService',
            data: { title: 'Inspection' },
            loadComponent: () =>
              import('./pages/diagnostics/inspection/inspection').then((m) => m.InspectionPage),
          },
        ],
      },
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
