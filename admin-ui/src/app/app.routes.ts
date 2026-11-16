import { Routes } from '@angular/router';
import { authGuard, guestGuard, roleGuard } from './core/auth/auth.guards';
import { Role } from './core/auth/auth.models';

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
            title: 'Cars | AutoService',
            data: { title: 'Cars' },
            loadComponent: () => import('./pages/reception/cars/cars').then((m) => m.CarsPage),
          },
          {
            path: 'clients',
            title: 'Clients | AutoService',
            canActivate: [roleGuard],
            data: { title: 'Clients', roles: ['ADMIN'] satisfies Role[] },
            loadComponent: () => import('./pages/reception/clients/clients').then((m) => m.ClientsPage),
          },
          {
            path: 'clients/:id',
            title: 'Client | AutoService',
            canActivate: [roleGuard],
            data: { title: 'Client', roles: ['ADMIN'] satisfies Role[] },
            loadComponent: () => import('./pages/reception/clients/client').then((m) => m.ClientPage),
          },
          {
            path: 'notifications',
            title: 'Notifications | AutoService',
            canActivate: [roleGuard],
            data: { title: 'Notifications', roles: ['ADMIN'] satisfies Role[] },
            loadComponent: () =>
              import('./pages/reception/notifications/notifications').then((m) => m.NotificationsPage),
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
      {
        path: 'warehouse',
        canActivate: [roleGuard],
        data: { roles: ['ADMIN', 'WAREHOUSE'] satisfies Role[] },
        children: [
          { path: '', pathMatch: 'full', redirectTo: 'parts' },
          {
            path: 'parts',
            title: 'Spare parts | AutoService',
            data: { title: 'Spare parts' },
            loadComponent: () => import('./pages/warehouse/parts/parts').then((m) => m.PartsPage),
          },
          {
            path: 'orders',
            title: 'Supplier orders | AutoService',
            data: { title: 'Supplier orders' },
            loadComponent: () => import('./pages/warehouse/orders/orders').then((m) => m.OrdersPage),
          },
          {
            path: 'requests',
            title: 'Part requests | AutoService',
            data: { title: 'Part requests' },
            loadComponent: () => import('./pages/warehouse/requests/requests').then((m) => m.PartRequestsPage),
          },
        ],
      },
      {
        path: 'billing',
        canActivate: [roleGuard],
        data: { roles: ['ADMIN', 'CASHIER'] satisfies Role[] },
        children: [
          { path: '', pathMatch: 'full', redirectTo: 'invoices' },
          {
            path: 'invoices',
            title: 'Invoices | AutoService',
            data: { title: 'Invoices', kind: 'invoices' },
            loadComponent: () => import('./pages/billing/documents/documents').then((m) => m.DocumentsPage),
          },
          {
            path: 'estimates',
            title: 'Estimates | AutoService',
            data: { title: 'Estimates', kind: 'estimates' },
            loadComponent: () => import('./pages/billing/documents/documents').then((m) => m.DocumentsPage),
          },
          {
            path: 'reports',
            title: 'Reports | AutoService',
            data: { title: 'Reports' },
            loadComponent: () => import('./pages/billing/reports/reports').then((m) => m.ReportsPage),
          },
        ],
      },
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
